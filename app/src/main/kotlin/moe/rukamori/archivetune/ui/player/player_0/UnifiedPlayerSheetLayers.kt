/*
 * YumaPlayer (2026) | Original work by MuwMix
 * https://github.com/MuwMx/YumaPlayer
 * GPL-3.0 License | Contributors: see git history
 */

package moe.rukamori.archivetune.ui.player.player_0

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import moe.rukamori.archivetune.constants.MiniPlayerHeight
import moe.rukamori.archivetune.mods.LocalActiveModStyle
import moe.rukamori.archivetune.mods.ModBackground
import moe.rukamori.archivetune.mods.ModImage
import moe.rukamori.archivetune.mods.rememberModAnimationAllowed
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.flow.StateFlow
import moe.rukamori.archivetune.constants.FloatingToolbarHorizontalPadding
import moe.rukamori.archivetune.ui.component.LikeBurstState
import moe.rukamori.archivetune.ui.player.player_0.buttons.PlayerAction
import moe.rukamori.archivetune.ui.player.player_0.scoped.FullPlayerVisualState
import moe.rukamori.archivetune.ui.player.player_0.scoped.SheetVerticalDragGestureHandler
import moe.rukamori.archivetune.ui.player.player_0.sett.PlayerMenuScreen
import moe.rukamori.archivetune.ui.state.PlayerUiState
import moe.rukamori.archivetune.ui.state.QueueUiState
import moe.rukamori.archivetune.ui.state.UpdateState

@Composable
internal fun UnifiedPlayerSheetLayers(
    state: PlayerUiState,
    queueState: QueueUiState,
    updateState: UpdateState,
    likeBurst: LikeBurstState? = null,
    miniHorizontalInset: Dp = FloatingToolbarHorizontalPadding,
    expansionFractionProvider: () -> Float,
    lyricsFractionProvider: () -> Float,
    queueFractionProvider: () -> Float,
    isPreparingLyricsProvider: () -> Boolean = { false },
    isPreparingQueueProvider: () -> Boolean = { false },
    playbackProgress: StateFlow<Long>,
    fullPlayerVisualState: FullPlayerVisualState,
    onAction: (PlayerAction) -> Unit,
    onCloseLyricsClick: () -> Unit,
    onCloseQueueClick: () -> Unit = {},
    onMoreQueueClick: () -> Unit = {},
    onOpenQueue: () -> Unit = {},
    onMoreLyricsClick: () -> Unit,
    onSearchLyricsClick: () -> Unit,
    onCollapseClick: () -> Unit,
    onExpandClick: () -> Unit,
    onSeek: (Float) -> Unit,
    onBackgroundStyleChanged: (Boolean) -> Unit,
    onImmersiveChanged: (Boolean) -> Unit,
    onOpenSettingsMenu: (PlayerMenuScreen) -> Unit,
    modifier: Modifier = Modifier,
    onSeekStarted: () -> Unit,
    dragHandler: SheetVerticalDragGestureHandler? = null,
    onBadgeClick: () -> Unit = {},
) {
    val density = LocalDensity.current.density
    val canvasState = rememberPlayerCanvasState(state.trackUrl, state.title, state.artist)

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = expansionFractionProvider().coerceIn(0f, 1f)
                }
        ) {
            PlayerBackgroundLayers(
                state = state,
                canvasState = canvasState,
                expansionFractionProvider = expansionFractionProvider,
                lyricsFractionProvider = lyricsFractionProvider,
                queueFractionProvider = queueFractionProvider,
                onColorsExtracted = { vibrant, darkMuted, gradient ->
                    onAction(PlayerAction.UpdateColors(vibrant, darkMuted, gradient))
                },
                likeBurst = likeBurst,
                onAction = onAction,
            )
        }

        val isMiniPlayerVisible by remember {
            derivedStateOf { expansionFractionProvider() < 0.05f }
        }

        val showMiniPlayer by remember {
            derivedStateOf { expansionFractionProvider() < 1f }
        }

        if (showMiniPlayer) {
            val modPlaybar = LocalActiveModStyle.current?.playbar
            // Playbar mod background: full width of the pill (the sheet clips it to the capsule shape).
            if (modPlaybar != null && !modPlaybar.background.isNone) {
                ModBackground(
                    spec = modPlaybar.background,
                    animate = rememberModAnimationAllowed() && isMiniPlayerVisible,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(MiniPlayerHeight)
                        .graphicsLayer {
                            val fraction = expansionFractionProvider()
                            alpha = (1f - (fraction / 0.3f)).coerceIn(0f, 1f)
                        },
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val fraction = expansionFractionProvider()
                        alpha = (1f - (fraction / 0.3f)).coerceIn(0f, 1f)
                    }
                    .padding(horizontal = miniHorizontalInset)
            ) {
                MiniPlayerContentInternal(
                    state = state,
                    expansionFractionProvider = expansionFractionProvider,
                    playbackProgress = playbackProgress,
                    onAction = onAction,
                    onMediaAreaClick = onExpandClick,
                    isVisible = isMiniPlayerVisible,
                    decoration = modPlaybar?.decorationGif?.let { ref ->
                        {
                            ModImage(
                                ref = ref,
                                contentScale = ContentScale.Fit,
                                animate = rememberModAnimationAllowed() && isMiniPlayerVisible,
                                modifier = Modifier.size(MiniPlayerDecorationSize),
                            )
                        }
                    },
                )
            }
        }

        val hasTrack by remember(state.title) {
            derivedStateOf { state.title.isNotEmpty() }
        }

        if (hasTrack) {
            val isFullPlayerMounted by remember {
                derivedStateOf { expansionFractionProvider() > 0.005f }
            }

            val isFullPlayerVisible by remember {
                derivedStateOf {
                    expansionFractionProvider() > 0.005f && maxOf(lyricsFractionProvider(), queueFractionProvider()) < 1f
                }
            }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val lyricsFraction = lyricsFractionProvider()
                            val expansionFraction = expansionFractionProvider()

                            alpha = expansionFraction.coerceIn(0f, 1f) *
                                    (1f - lyricsFraction.coerceIn(0f, 1f))

                            translationY = if (expansionFraction <= 0.005f) {
                                10000f
                            } else {
                                (1f - expansionFraction) * (150f * density) -
                                        (200f * density * lyricsFraction)
                            }
                        }
                ) {
                    FullPlayer(
                        state = state,
                        canvasState = canvasState,
                        playbackProgress = playbackProgress,
                        updateState = updateState,
                        slideOffset = expansionFractionProvider,
                        onCollapseClick = onCollapseClick,
                        onAction = onAction,
                        onSeek = onSeek,
                        onBackgroundStyleChanged = onBackgroundStyleChanged,
                        onOpenSettingsMenu = onOpenSettingsMenu,
                        onOpenQueue = onOpenQueue,
                        onSeekStarted = onSeekStarted,
                        lyricsFractionProvider = lyricsFractionProvider,
                        queueFractionProvider = queueFractionProvider,
                        isVisible = isFullPlayerVisible,
                        likeBurst = likeBurst,
                        onBadgeClick = onBadgeClick,
                    )
                }


            val isLyricsMounted by remember {
                derivedStateOf { lyricsFractionProvider() > 0.001f || isPreparingLyricsProvider() }
            }

            if (isLyricsMounted) {
                PlayerLyricsLayer(
                    state = state,
                    lyricsFractionProvider = lyricsFractionProvider,
                    playbackProgress = playbackProgress,
                    onAction = onAction,
                    onCloseLyricsClick = onCloseLyricsClick,
                    onMoreLyricsClick = onMoreLyricsClick,
                    onSearchLyricsClick = onSearchLyricsClick,
                    onSeek = onSeek,
                    onSeekStarted = onSeekStarted,
                    dragHandler = dragHandler,
                )
            }

            val isQueueMounted by remember {
                derivedStateOf { queueFractionProvider() > 0.001f || isPreparingQueueProvider() }
            }

            if (isQueueMounted) {
                PlayerQueueLayer(
                    state = state,
                    queueState = queueState,
                    queueFractionProvider = queueFractionProvider,
                    onAction = onAction,
                    onCloseQueueClick = onCloseQueueClick,
                    onMoreQueueClick = onMoreQueueClick,
                    dragHandler = dragHandler,
                )
            }
        }
    }
}

private val MiniPlayerDecorationSize = 32.dp
