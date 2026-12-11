/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.ui.screens.home.foryou

import androidx.compose.runtime.Immutable
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.navigation.NavController
import moe.rukamori.archivetune.extensions.toMediaItem
import moe.rukamori.archivetune.extensions.togglePlayPause
import moe.rukamori.archivetune.models.MediaMetadata
import moe.rukamori.archivetune.models.toMediaMetadata
import moe.rukamori.archivetune.playback.PlayerConnection
import moe.rukamori.archivetune.playback.queues.ListQueue
import moe.rukamori.archivetune.playback.queues.YouTubeQueue

/**
 * What the "For you" UI may do, so the bubble and its rows never hold the player connection or the
 * navigation controller themselves.
 */
@Immutable
internal data class ForYouActions(
    val currentMediaId: () -> String?,
    val isPlaying: () -> Boolean,
    val onSongClick: (ForYouSong) -> Unit,
    val onArtistClick: (ForYouArtist) -> Unit,
)

@Composable
internal fun rememberForYouActions(
    mediaMetadata: () -> MediaMetadata?,
    isPlaying: () -> Boolean,
    playerConnection: PlayerConnection,
    navController: NavController,
): ForYouActions =
    remember(mediaMetadata, isPlaying, playerConnection, navController) {
        ForYouActions(
            currentMediaId = { mediaMetadata()?.id },
            isPlaying = isPlaying,
            onSongClick = { song -> playerConnection.playForYouSong(song, mediaMetadata()?.id) },
            onArtistClick = { artist -> navController.navigate("artist/${artist.id}") },
        )
    }

/** Plays a recommended song exactly like Quick Picks does (toggle if current, otherwise start a radio). */
internal fun PlayerConnection.playForYouSong(
    song: ForYouSong,
    currentMediaId: String?,
) {
    if (song.id == currentMediaId) {
        player.togglePlayPause()
        return
    }
    when (song) {
        is ForYouSong.Local -> {
            playQueue(
                if (song.song.song.isLocal) {
                    ListQueue(items = listOf(song.song.toMediaItem()))
                } else {
                    YouTubeQueue.radio(song.song.toMediaMetadata())
                },
            )
        }

        is ForYouSong.Remote -> playQueue(YouTubeQueue.radio(song.item.toMediaMetadata()))
    }
}

/** Convenience for callers that only need to know whether the bubble has anything to show. */
@Composable
internal fun rememberForYouContent(
    quickPicks: List<moe.rukamori.archivetune.db.entities.Song>,
    similarRecommendations: List<moe.rukamori.archivetune.models.SimilarRecommendation>,
): ForYouContent =
    remember(quickPicks, similarRecommendations) {
        ForYouContent.from(quickPicks, similarRecommendations)
    }
