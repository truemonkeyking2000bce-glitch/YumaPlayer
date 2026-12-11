/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.ui.screens.home.services

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import moe.rukamori.archivetune.R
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
