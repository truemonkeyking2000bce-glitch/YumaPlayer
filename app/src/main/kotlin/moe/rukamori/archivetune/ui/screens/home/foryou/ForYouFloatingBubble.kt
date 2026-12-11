/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.ui.screens.home.foryou

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import moe.rukamori.archivetune.LocalAnimationsDisabled
import moe.rukamori.archivetune.R
import moe.rukamori.archivetune.ui.theme.yumaClickable
import kotlin.math.abs

private val OrbSize = 60.dp
private val OrbMargin = 16.dp

/**
 * Hides the floating orb while the feed scrolls down and brings it back on scroll up. Attach
 * [nestedScrollConnection] above the feed; it never consumes scroll.
 */
@Stable
internal class ForYouBubbleScrollState {
    var isOrbShown by mutableStateOf(true)
        private set

    private var accumulated = 0f

    val nestedScrollConnection =
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                val dy = consumed.y
                if (dy == 0f) return Offset.Zero
                accumulated = if ((accumulated < 0f) == (dy < 0f)) accumulated + dy else dy
                if (abs(accumulated) > TOGGLE_DISTANCE_PX) {
                    isOrbShown = accumulated > 0f
                    accumulated = 0f
                }
                return Offset.Zero
            }
        }

    private companion object {
        const val TOGGLE_DISTANCE_PX = 48f
    }
}

/**
 * Floating "For you" bubble: a small orb above the bottom bars that expands into a recommendations card.
 * Must be placed in a full-size [BoxScope] overlaying the feed. [bottomInset] keeps it clear of the
 * player, navigation bar and service switcher.
 */
@Composable
internal fun BoxScope.ForYouFloatingBubble(
    content: ForYouContent,
    scrollState: ForYouBubbleScrollState,
    bottomInset: Dp,
    actions: ForYouActions,
    onHideBubble: () -> Unit,
) {
    if (content.isEmpty) return

    val animationsDisabled = LocalAnimationsDisabled.current
    var expanded by rememberSaveable { mutableStateOf(false) }

    val orbVisibility by animateFloatAsState(
        targetValue = if (scrollState.isOrbShown && !expanded) 1f else 0f,
        animationSpec = if (animationsDisabled) snap() else tween(durationMillis = 220),
        label = "forYouOrbVisibility",
    )
    val expansion by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = if (animationsDisabled) snap() else spring(dampingRatio = 0.82f, stiffness = 520f),
        label = "forYouExpansion",
    )
    // Composition only changes when the panel appears/disappears, not on every animation frame.
    val isPanelPresent by remember { derivedStateOf { expansion > 0.001f } }
    val isOrbPresent by remember { derivedStateOf { orbVisibility > 0.001f } }

    if (expanded) {
        BackHandler { expanded = false }
    }

    if (isPanelPresent) {
        // Plain translucent scrim: no blur, so nothing behind it has to be re-rendered.
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = expansion }
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { expanded = false },
                    ),
        )

        Box(
            modifier =
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = OrbMargin, start = OrbMargin, bottom = bottomInset + OrbMargin)
                    .widthIn(max = 380.dp)
                    .fillMaxWidth()
                    .graphicsLayer {
                        val p = expansion
                        alpha = p
                        val scale = 0.55f + 0.45f * p
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = TransformOrigin(1f, 1f)
                        shadowElevation = 14.dp.toPx()
                        shape = ForYouPanelShape
                        clip = true
                    }
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            ForYouPanelBody(
                content = content,
                actions = actions,
                trailing = {
                    TextButton(onClick = {
                        expanded = false
                        onHideBubble()
                    }) {
                        Text(stringResource(R.string.for_you_hide_bubble))
                    }
                    IconButton(onClick = { expanded = false }) {
                        Icon(
                            painter = painterResource(R.drawable.close),
                            contentDescription = stringResource(R.string.for_you_close),
                        )
                    }
                },
                onNavigate = { expanded = false },
            )
        }
    }

    if (isOrbPresent) {
        val openLabel = stringResource(R.string.for_you_open)
        ForYouOrb(
            artworkUrl = content.songs.firstOrNull()?.thumbnailUrl ?: content.artists.firstOrNull()?.thumbnailUrl,
            modifier =
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = OrbMargin, bottom = bottomInset + OrbMargin)
                    .graphicsLayer {
                        val v = orbVisibility
                        alpha = v
                        translationX = (1f - v) * (OrbSize + OrbMargin).toPx()
                        shadowElevation = 10.dp.toPx()
                        shape = CircleShape
                    }
                    .semantics { contentDescription = openLabel }
                    .yumaClickable(onClick = { expanded = true }),
        )
    }
}

@Composable
private fun ForYouOrb(
    artworkUrl: String?,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    // Static sweep ring, built once per palette.
    val ring =
        remember(colorScheme.primary, colorScheme.tertiary, colorScheme.secondary) {
            Brush.sweepGradient(
                listOf(colorScheme.primary, colorScheme.tertiary, colorScheme.secondary, colorScheme.primary),
            )
        }
    Box(modifier = modifier.size(OrbSize)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(ring)
                    .padding(3.dp)
                    .clip(CircleShape)
                    .background(colorScheme.surfaceContainerHighest),
        ) {
            if (artworkUrl != null) {
                AsyncImage(
                    model = artworkUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    painter = painterResource(R.drawable.auto_awesome),
                    contentDescription = null,
                    tint = colorScheme.primary,
                )
            }
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier
                    .align(Alignment.TopStart)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(colorScheme.primary)
                    .border(2.dp, colorScheme.surface, CircleShape),
        ) {
            Icon(
                painter = painterResource(R.drawable.auto_awesome),
                contentDescription = null,
                tint = colorScheme.onPrimary,
                modifier = Modifier.size(12.dp),
            )
        }
    }
}
