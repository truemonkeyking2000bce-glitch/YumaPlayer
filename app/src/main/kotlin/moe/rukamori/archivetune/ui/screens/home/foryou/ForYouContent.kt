/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.ui.screens.home.foryou

import androidx.compose.runtime.Immutable
import moe.rukamori.archivetune.db.entities.Artist
import moe.rukamori.archivetune.db.entities.Song
import moe.rukamori.archivetune.innertube.models.ArtistItem
import moe.rukamori.archivetune.innertube.models.SongItem
import moe.rukamori.archivetune.models.SimilarRecommendation

/** A recommended song: either one of Quick Picks (local DB) or a song from similar recommendations. */
@Immutable
internal sealed interface ForYouSong {
    val id: String
    val title: String
    val subtitle: String
    val thumbnailUrl: String?

    @Immutable
    data class Local(val song: Song) : ForYouSong {
        override val id: String get() = song.id
        override val title: String get() = song.song.title
        override val subtitle: String get() = song.artists.joinToString(", ") { it.name }
        override val thumbnailUrl: String? get() = song.song.thumbnailUrl
    }

    @Immutable
    data class Remote(val item: SongItem) : ForYouSong {
        override val id: String get() = item.id
        override val title: String get() = item.title
        override val subtitle: String get() = item.artists.joinToString(", ") { it.name }
        override val thumbnailUrl: String? get() = item.thumbnail
    }
}

@Immutable
internal data class ForYouArtist(
    val id: String,
    val name: String,
    val thumbnailUrl: String?,
)

@Immutable
internal data class ForYouContent(
    val songs: List<ForYouSong>,
    val artists: List<ForYouArtist>,
) {
    val isEmpty: Boolean get() = songs.isEmpty() && artists.isEmpty()

    companion object {
        const val MAX_SONGS = 12
        const val MAX_ARTISTS = 10

        val Empty = ForYouContent(emptyList(), emptyList())

        /**
         * Builds the bubble from data Home already loaded: Quick Picks first (they are the app's own
         * recommendations), topped up with songs from "similar to" shelves; artists come from those shelves
         * and their seed artists. No network request is made here.
         */
        fun from(
            quickPicks: List<Song>,
            similarRecommendations: List<SimilarRecommendation>,
        ): ForYouContent {
            val songs = LinkedHashMap<String, ForYouSong>()
            quickPicks.forEach { song ->
                if (songs.size < MAX_SONGS) songs.putIfAbsent(song.id, ForYouSong.Local(song))
            }
            similarRecommendations.forEach { recommendation ->
                recommendation.items.filterIsInstance<SongItem>().forEach { item ->
                    if (songs.size < MAX_SONGS) songs.putIfAbsent(item.id, ForYouSong.Remote(item))
                }
            }

            val artists = LinkedHashMap<String, ForYouArtist>()
            similarRecommendations.forEach { recommendation ->
                val seed = recommendation.title
                if (seed is Artist && artists.size < MAX_ARTISTS) {
                    artists.putIfAbsent(seed.id, ForYouArtist(seed.id, seed.title, seed.thumbnailUrl))
                }
                recommendation.items.filterIsInstance<ArtistItem>().forEach { item ->
                    if (artists.size < MAX_ARTISTS) {
                        artists.putIfAbsent(item.id, ForYouArtist(item.id, item.title, item.thumbnail))
                    }
                }
            }

            return ForYouContent(songs.values.toList(), artists.values.toList())
        }
    }
}
