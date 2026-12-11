/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.ui.screens.home.services

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import moe.rukamori.archivetune.LocalAnimationsDisabled
import moe.rukamori.archivetune.LocalPlayerAwareWindowInsets
import moe.rukamori.archivetune.R
import moe.rukamori.archivetune.ui.haptics.rememberYumaHaptics
import moe.rukamori.archivetune.ui.theme.yumaClickable
import kotlin.math.abs

/** A music service the Home switcher can activate. */
enum class MusicService(
    @StringRes val labelRes: Int,
    @DrawableRes val iconRes: Int,
    /** Brand artwork is drawn untinted. */
    val isBrandBitmap: Boolean,
) {
    YOUTUBE_MUSIC(R.string.service_youtube_music, R.drawable.yt_music_icon, isBrandBitmap = false),
    SPOTIFY(R.string.service_spotify, R.drawable.spotify_icon, isBrandBitmap = true),
    LOCAL(R.string.service_local, R.drawable.library_music, isBrandBitmap = false),
}

/** What selecting a provider in the switcher does. */
internal enum class ServiceSelectionAction {
    SHOW_YOUTUBE_HOME,
    SHOW_SPOTIFY_HOME,
    CONNECT_SPOTIFY,
    OPEN_LOCAL,
    NONE,
}

@Immutable
internal data class ServiceSwitcherState(
    val services: List<MusicService>,
    val active: MusicService,
    val spotifyConnected: Boolean,
) {
    val activeIndex: Int get() = services.indexOf(active)

    /** Maps a tap or swipe onto [service] to the action it should perform. */
    fun actionFor(service: MusicService): ServiceSelectionAction =
        when {
            service == active -> ServiceSelectionAction.NONE
            service == MusicService.YOUTUBE_MUSIC -> ServiceSelectionAction.SHOW_YOUTUBE_HOME
            service == MusicService.SPOTIFY && spotifyConnected -> ServiceSelectionAction.SHOW_SPOTIFY_HOME
            service == MusicService.SPOTIFY -> ServiceSelectionAction.CONNECT_SPOTIFY
            else -> ServiceSelectionAction.OPEN_LOCAL
        }

    /**
     * The provider a horizontal swipe lands on. The highlight follows the finger, so dragging right moves
     * toward the next provider on the right. Any drag beyond [thresholdPx] moves at least one step; a long
     * drag lands on whichever provider is under the dragged highlight.
     */
    fun swipeTarget(
        dragPx: Float,
        thresholdPx: Float,
        nearestIndexToDraggedHighlight: Int,
    ): MusicService {
        val current = activeIndex
        if (abs(dragPx) < thresholdPx) return active
        val step = if (dragPx > 0f) 1 else -1
        val target =
            if (nearestIndexToDraggedHighlight != current) {
                nearestIndexToDraggedHighlight
            } else {
                current + step
            }
        return services[target.coerceIn(0, services.lastIndex)]
    }

    companion object {
        /**
         * All providers are always listed so they can be reached by swiping. Spotify reads as "Connect" until
         * the user logs in. LOCAL is never "active" on Home: it opens the on-device library instead.
         */
        fun resolve(
            spotifyConnected: Boolean,
            useSpotifyHome: Boolean,
        ): ServiceSwitcherState {
            val active = if (spotifyConnected && useSpotifyHome) MusicService.SPOTIFY else MusicService.YOUTUBE_MUSIC
            return ServiceSwitcherState(
                services = listOf(MusicService.YOUTUBE_MUSIC, MusicService.SPOTIFY, MusicService.LOCAL),
                active = active,
                spotifyConnected = spotifyConnected,
            )
        }
    }
}

private val SwitcherBarHeight = 52.dp
private val SwitcherVerticalMargin = 6.dp
private val SwipeThreshold = 36.dp

/** Total vertical space the switcher reserves above the player/navigation insets. */
val ServiceSwitcherReservedHeight = SwitcherBarHeight + SwitcherVerticalMargin * 2

/**
 * Hosts a Home screen with the service switcher docked above the mini player. The content sees the extra
 * height in [LocalPlayerAwareWindowInsets], so lists pad themselves and floating UI stays above the bar.
 * Switching only changes which home feed is shown; playback is never interrupted.
 */
@Composable
fun ServiceSwitcherHost(
    enabled: Boolean,
    spotifyConnected: Boolean,
    useSpotifyHome: Boolean,
    onSelectHomeService: (MusicService) -> Unit,
    onConnectSpotify: () -> Unit,
    onOpenLocal: () -> Unit,
    content: @Composable (showSpotifyHome: Boolean) -> Unit,
) {
    val showSpotifyHome = spotifyConnected && useSpotifyHome
    val animationsDisabled = LocalAnimationsDisabled.current

    if (!enabled) {
        content(showSpotifyHome)
        return
    }

    val baseInsets = LocalPlayerAwareWindowInsets.current
    val contentInsets = remember(baseInsets) { baseInsets.add(WindowInsets(bottom = ServiceSwitcherReservedHeight)) }
    val state = remember(spotifyConnected, useSpotifyHome) { ServiceSwitcherState.resolve(spotifyConnected, useSpotifyHome) }

    Box(modifier = Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalPlayerAwareWindowInsets provides contentInsets) {
            if (animationsDisabled) {
                content(showSpotifyHome)
            } else {
                // Alpha-only crossfade between the two feeds.
                Crossfade(targetState = showSpotifyHome, label = "homeServiceCrossfade") { spotify ->
                    content(spotify)
                }
            }
        }

        ServiceSwitcherBar(
            state = state,
            onSelect = { service ->
                when (state.actionFor(service)) {
                    ServiceSelectionAction.SHOW_YOUTUBE_HOME -> onSelectHomeService(MusicService.YOUTUBE_MUSIC)
                    ServiceSelectionAction.SHOW_SPOTIFY_HOME -> onSelectHomeService(MusicService.SPOTIFY)
                    ServiceSelectionAction.CONNECT_SPOTIFY -> onConnectSpotify()
                    ServiceSelectionAction.OPEN_LOCAL -> onOpenLocal()
                    ServiceSelectionAction.NONE -> Unit
                }
            },
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = baseInsets.asPaddingValues().calculateBottomPadding() + SwitcherVerticalMargin),
        )
    }
}

/**
 * Pressable, swipeable service bar. Tap a provider, or drag sideways: the highlight follows the finger and
 * settles on the provider it is released over. The highlight is drawn in the draw phase and moved with an
 * animated x/width, so dragging or switching never re-measures the row.
 */
@Composable
internal fun ServiceSwitcherBar(
    state: ServiceSwitcherState,
    onSelect: (MusicService) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val animationsDisabled = LocalAnimationsDisabled.current
    val haptics = rememberYumaHaptics()
    val scope = rememberCoroutineScope()
    val itemBounds = remember { mutableStateMapOf<MusicService, Pair<Float, Float>>() }
    val indicatorX = remember { Animatable(0f) }
    val indicatorWidth = remember { Animatable(0f) }
    val activeBounds = itemBounds[state.active]
    val currentState by rememberUpdatedState(state)
    val currentOnSelect by rememberUpdatedState(onSelect)

    suspend fun settleOn(service: MusicService) {
        val (x, width) = itemBounds[service] ?: return
        if (animationsDisabled || indicatorWidth.value == 0f) {
            indicatorX.snapTo(x)
            indicatorWidth.snapTo(width)
        } else {
            val spec = spring<Float>(dampingRatio = 0.8f, stiffness = 420f)
            coroutineScope {
                launch { indicatorX.animateTo(x, spec) }
                launch { indicatorWidth.animateTo(width, spec) }
            }
        }
    }

    LaunchedEffect(activeBounds, animationsDisabled) {
        settleOn(state.active)
    }

    val barLabel = stringResource(R.string.service_switcher_label)
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .padding(horizontal = 16.dp)
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .height(SwitcherBarHeight)
                .clip(CircleShape)
                // Solid surface instead of a backdrop blur: no per-frame blur over the feed.
                .background(colorScheme.surfaceContainerHigh.copy(alpha = 0.96f))
                .border(1.dp, colorScheme.outlineVariant.copy(alpha = 0.5f), CircleShape)
                .semantics { contentDescription = barLabel }
                .pointerInput(Unit) {
                    val threshold = SwipeThreshold.toPx()
                    var drag = 0f
                    var startX = 0f
                    detectHorizontalDragGestures(
                        onDragStart = {
                            drag = 0f
                            startX = indicatorX.value
                        },
                        onHorizontalDrag = { change, dx ->
                            change.consume()
                            drag += dx
                            val bounds = itemBounds.values
                            val minX = bounds.minOfOrNull { it.first } ?: 0f
                            val maxX = bounds.maxOfOrNull { it.first } ?: 0f
                            scope.launch { indicatorX.snapTo((startX + drag).coerceIn(minX, maxX)) }
                        },
                        onDragEnd = {
                            val snapshot = currentState
                            val highlightCenter = indicatorX.value + indicatorWidth.value / 2f
                            val nearest =
                                snapshot.services.indices.minByOrNull { index ->
                                    val (x, width) = itemBounds[snapshot.services[index]] ?: (Float.MAX_VALUE to 0f)
                                    abs(x + width / 2f - highlightCenter)
                                } ?: snapshot.activeIndex
                            val target = snapshot.swipeTarget(drag, threshold, nearest)
                            if (target != snapshot.active) {
                                haptics.click()
                                currentOnSelect(target)
                            }
                            // Settle on the provider that is now active (a connect/open action leaves it unchanged).
                            scope.launch { settleOn(currentState.active) }
                        },
                        onDragCancel = {
                            scope.launch { settleOn(currentState.active) }
                        },
                    )
                },
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(4.dp)
                    .drawBehind {
                        val width = indicatorWidth.value
                        if (width > 0f) {
                            drawRoundRect(
                                color = colorScheme.secondaryContainer,
                                topLeft = Offset(indicatorX.value, 0f),
                                size = Size(width, size.height),
                                cornerRadius = CornerRadius(size.height / 2f),
                            )
                        }
                    },
        ) {
            state.services.forEach { service ->
                ServicePill(
                    service = service,
                    isActive = service == state.active,
                    needsConnect = service == MusicService.SPOTIFY && !state.spotifyConnected,
                    onClick = { onSelect(service) },
                    modifier =
                        Modifier
                            .weight(1f)
                            .onPlaced { coordinates ->
                                itemBounds[service] = coordinates.positionInParent().x to coordinates.size.width.toFloat()
                            },
                )
            }
        }
    }
}

@Composable
private fun ServicePill(
    service: MusicService,
    isActive: Boolean,
    needsConnect: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val contentColor = if (isActive) colorScheme.onSecondaryContainer else colorScheme.onSurfaceVariant
    val label = stringResource(if (needsConnect) R.string.service_spotify_connect else service.labelRes)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier =
            modifier
                .fillMaxHeight()
                .clip(RoundedCornerShape(50))
                .semantics {
                    role = Role.Tab
                    selected = isActive
                }
                .yumaClickable(onClick = onClick)
                .padding(horizontal = 10.dp),
    ) {
        if (service.isBrandBitmap) {
            Image(
                painter = painterResource(service.iconRes),
                contentDescription = null,
                alpha = if (needsConnect) 0.6f else 1f,
                modifier = Modifier.size(20.dp).clip(CircleShape),
            )
        } else {
            Icon(
                painter = painterResource(service.iconRes),
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
