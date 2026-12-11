/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidatePlacement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import moe.rukamori.archivetune.LocalAnimationIntensity
import moe.rukamori.archivetune.constants.AnimationIntensity
import kotlin.math.abs

/**
 * Timing/offset parameters for one reveal, per [AnimationIntensity]. Pure data so it can be unit tested.
 */
data class RevealSpec(
    val offsetDp: Float,
    val startScale: Float,
    val durationMillis: Int,
    val staggerMillis: Long,
    val maxStaggerSlots: Int,
) {
    fun delayForSlot(slot: Int): Long = slot.coerceIn(0, maxStaggerSlots) * staggerMillis

    companion object {
        val Full = RevealSpec(offsetDp = 28f, startScale = 0.965f, durationMillis = 420, staggerMillis = 45L, maxStaggerSlots = 6)
        val Subtle = RevealSpec(offsetDp = 10f, startScale = 1f, durationMillis = 240, staggerMillis = 25L, maxStaggerSlots = 4)

        fun forIntensity(intensity: AnimationIntensity): RevealSpec? =
            when (intensity) {
                AnimationIntensity.OFF -> null
                AnimationIntensity.SUBTLE -> Subtle
                AnimationIntensity.FULL -> Full
            }
    }
}

/**
 * Remembers which items already played their scroll-in animation, so each item animates once: scrolling
 * back up never replays it, and fast flings skip it entirely (no work while the list is moving quickly).
 *
 * Attach [nestedScrollConnection] to an ancestor of the scrolling list to enable fling detection.
 */
@Stable
class ScrollRevealState internal constructor(initiallyRevealed: Collection<String>) {
    private val revealed = LinkedHashSet<String>(initiallyRevealed)

    /**
     * Reveals only start after the user's first scroll. Whatever is composed while the screen loads shows
     * immediately, so loading never also pays for a burst of animations. A restored state is already armed.
     */
    private var armed = initiallyRevealed.isNotEmpty()
    private var burstStartNanos = Long.MIN_VALUE
    private var burstCount = 0

    internal var isFastScrolling = false
        private set

    /**
     * Claims [key] for a reveal. Returns the stagger slot (0, 1, 2, …) for items that appear together,
     * or -1 when the item must be shown immediately (already revealed, or the list is flinging fast).
     */
    fun claim(key: String, nowNanos: Long): Int {
        if (!revealed.add(key)) return -1
        trimIfNeeded()
        if (!armed || isFastScrolling) return -1
        if (burstStartNanos == Long.MIN_VALUE || nowNanos - burstStartNanos > BURST_WINDOW_NANOS) {
            burstStartNanos = nowNanos
            burstCount = 0
        }
        return burstCount++
    }

    fun hasRevealed(key: String): Boolean = key in revealed

    internal fun snapshot(): List<String> = revealed.toList()

    internal fun setFastScrolling(fast: Boolean) {
        isFastScrolling = fast
    }

    internal fun arm() {
        armed = true
    }

    private fun trimIfNeeded() {
        if (revealed.size <= MAX_REMEMBERED_KEYS) return
        val iterator = revealed.iterator()
        repeat(revealed.size - MAX_REMEMBERED_KEYS) {
            iterator.next()
            iterator.remove()
        }
    }

    val nestedScrollConnection: NestedScrollConnection =
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // A drag by the user's finger is never "too fast" to reveal, and arms reveals.
                if (source == NestedScrollSource.UserInput) {
                    arm()
                    setFastScrolling(false)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                setFastScrolling(abs(available.y) > FAST_FLING_VELOCITY_PX || abs(available.x) > FAST_FLING_VELOCITY_PX)
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                setFastScrolling(false)
                return Velocity.Zero
            }
        }

    companion object {
        internal const val BURST_WINDOW_NANOS = 120_000_000L
        internal const val MAX_REMEMBERED_KEYS = 300
        internal const val FAST_FLING_VELOCITY_PX = 9_000f

        fun create(initiallyRevealed: Collection<String> = emptyList()): ScrollRevealState =
            ScrollRevealState(initiallyRevealed)

        /** An already-armed state, for screens that should reveal from the first frame (and tests). */
        fun createArmed(): ScrollRevealState = ScrollRevealState(emptyList()).also { it.arm() }

        val Saver =
            listSaver<ScrollRevealState, String>(
                save = { it.snapshot() },
                restore = { ScrollRevealState(it) },
            )
    }
}

@Composable
fun rememberScrollRevealState(): ScrollRevealState =
    rememberSaveable(saver = ScrollRevealState.Saver) { ScrollRevealState.create() }

/**
 * Fades and slides an item in the first time it is composed (lazy lists compose items as they scroll into
 * view). Only `alpha`, `translationY` and `scale` on a graphics layer are animated, so a reveal never
 * re-measures layout. The layer only exists while animating; afterwards the item is placed plainly (the
 * Compose counterpart of dropping `will-change` once a transition ends).
 *
 * A null [state] or an [AnimationIntensity.OFF] motion level makes this a no-op.
 */
fun Modifier.scrollReveal(state: ScrollRevealState?, key: String): Modifier =
    if (state == null) this else this then ScrollRevealElement(state, key)

private data class ScrollRevealElement(
    val state: ScrollRevealState,
    val key: String,
) : ModifierNodeElement<ScrollRevealNode>() {
    override fun create(): ScrollRevealNode = ScrollRevealNode(state, key)

    override fun update(node: ScrollRevealNode) {
        node.update(state, key)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "scrollReveal"
        properties["key"] = key
    }
}

private class ScrollRevealNode(
    private var state: ScrollRevealState,
    private var key: String,
) : Modifier.Node(),
    LayoutModifierNode,
    CompositionLocalConsumerModifierNode {
    private var progress: Animatable<Float, AnimationVector1D>? = null
    private var offsetPx = 0f
    private var startScale = 1f

    override val shouldAutoInvalidate: Boolean = false

    override fun onAttach() {
        startIfNeeded(requestPlacement = false)
    }

    override fun onDetach() {
        progress = null
    }

    fun update(newState: ScrollRevealState, newKey: String) {
        if (newState === state && newKey == key) return
        state = newState
        key = newKey
        startIfNeeded(requestPlacement = true)
    }

    private fun startIfNeeded(requestPlacement: Boolean) {
        val spec = RevealSpec.forIntensity(currentValueOf(LocalAnimationIntensity))
        val slot = if (spec == null) -1 else state.claim(key, System.nanoTime())
        if (spec == null || slot < 0) {
            if (progress != null) {
                progress = null
                if (requestPlacement) invalidatePlacement()
            }
            return
        }

        offsetPx = spec.offsetDp * currentValueOf(LocalDensity).density
        startScale = spec.startScale
        val animatable = Animatable(0f)
        progress = animatable
        if (requestPlacement) invalidatePlacement()

        coroutineScope.launch {
            delay(spec.delayForSlot(slot))
            animatable.animateTo(1f, tween(spec.durationMillis, easing = FastOutSlowInEasing))
            if (progress === animatable) {
                progress = null
                invalidatePlacement()
            }
        }
    }

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints,
    ): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            val animatable = progress
            if (animatable == null) {
                placeable.place(0, 0)
            } else {
                placeable.placeWithLayer(0, 0) {
                    // Reading the animatable here only invalidates this layer, never layout.
                    val p = animatable.value
                    alpha = p
                    translationY = (1f - p) * offsetPx
                    if (startScale != 1f) {
                        val scale = startScale + (1f - startScale) * p
                        scaleX = scale
                        scaleY = scale
                    }
                }
            }
        }
    }
}

/** Reveal state of the screen currently being composed; null disables scroll-in animations. */
val LocalScrollRevealState = androidx.compose.runtime.staticCompositionLocalOf<ScrollRevealState?> { null }

/** [scrollReveal] using [LocalScrollRevealState]. */
@Composable
fun Modifier.revealOnScroll(key: String): Modifier = scrollReveal(LocalScrollRevealState.current, key)
