/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.ui.screens.home.services

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import moe.rukamori.archivetune.LocalAnimationsDisabled
import moe.rukamori.archivetune.LocalPlayerAwareWindowInsets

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
