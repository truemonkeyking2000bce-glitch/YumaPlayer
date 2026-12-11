/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.ui.screens.home.genres

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.lazy.LazyListPrefetchStrategy
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import moe.rukamori.archivetune.R
import moe.rukamori.archivetune.constants.GenreColumnSource
import moe.rukamori.archivetune.constants.GenreColumnSourceKey
import moe.rukamori.archivetune.innertube.models.PlaylistItem
import moe.rukamori.archivetune.innertube.pages.MoodAndGenres
import moe.rukamori.archivetune.ui.main.LocalDatabase
import moe.rukamori.archivetune.ui.motion.ScrollRevealState
import moe.rukamori.archivetune.ui.motion.scrollReveal
import moe.rukamori.archivetune.ui.navigation.buildYouTubeBrowseRoute
import moe.rukamori.archivetune.ui.screens.Screens
import moe.rukamori.archivetune.ui.screens.home.HomeLayoutConfig
import moe.rukamori.archivetune.ui.screens.home.HomeSectionHeader
import moe.rukamori.archivetune.ui.screens.moodandgenres.MoodAndGenresViewModel
import moe.rukamori.archivetune.ui.theme.YdsInsets
import moe.rukamori.archivetune.utils.rememberEnumPreference


/** One entry of the first (swappable) column when it shows the user's playlists. */
@Immutable
internal data class GenreColumnPlaylist(
    val key: String,
    val title: String,
    val songCount: Int?,
    val thumbnailUrl: String?,
    val route: String,
)

/**
 * Splits genres into columns of [TILES_PER_COLUMN]. The first column reserves one slot for the swap
 * control, so it carries one tile fewer. Pure so the chunking can be unit tested.
 */
internal fun <T> chunkIntoGenreColumns(items: List<T>, tilesPerColumn: Int = TILES_PER_COLUMN): List<List<T>> {
    if (items.isEmpty()) return listOf(emptyList())
    val firstSize = (tilesPerColumn - 1).coerceAtLeast(1)
    val first = items.take(firstSize)
    val rest = items.drop(firstSize).chunked(tilesPerColumn)
    return listOf(first) + rest
}

/**
 * Horizontal sliding genre columns. The first column has a swap control at the bottom that switches that
 * column between genres and the user's playlists; the choice is persisted.
 *
 * Genres come from the existing Explore data source ([MoodAndGenresViewModel]); playlists come from the
 * local database plus the account playlists Home already loaded. No other data flow is touched.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun GenreColumnsSection(
    accountPlaylists: List<PlaylistItem>,
    navController: NavController,
    revealState: ScrollRevealState?,
    modifier: Modifier = Modifier,
    viewModel: MoodAndGenresViewModel = hiltViewModel(),
) {
    val genres by viewModel.moodAndGenres.collectAsStateWithLifecycle()
    var source by rememberEnumPreference(GenreColumnSourceKey, GenreColumnSource.GENRES)
    val database = LocalDatabase.current
    val localPlaylists by remember(database) { database.playlistsByNameAsc() }
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val playlists =
        remember(localPlaylists, accountPlaylists) {
            val local =
                localPlaylists.map { playlist ->
                    GenreColumnPlaylist(
                        key = "local_${playlist.id}",
                        title = playlist.title,
                        songCount = playlist.songCount,
                        thumbnailUrl = playlist.thumbnails.firstOrNull(),
                        route = "local_playlist/${playlist.id}",
                    )
                }
            val remote =
                accountPlaylists.map { playlist ->
                    GenreColumnPlaylist(
                        key = "account_${playlist.id}",
                        title = playlist.title,
                        songCount = null,
                        thumbnailUrl = playlist.thumbnail,
                        route = "online_playlist/${playlist.id}",
                    )
                }
            local + remote
        }

    val genreItems = genres.orEmpty()
    val genreColumns = remember(genreItems) { chunkIntoGenreColumns(genreItems) }

    Column(modifier = modifier.fillMaxWidth()) {
        HomeSectionHeader(
            title = stringResource(R.string.genre_columns_title),
            onClick = { navController.navigate(Screens.MoodAndGenres.route) },
        )

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val columnWidth = HomeLayoutConfig.cardWidth(maxWidth)
            val horizontalInsets = YdsInsets.stableSystemBars.only(WindowInsetsSides.Horizontal).asPaddingValues()
            val layoutDirection = LocalLayoutDirection.current
            val startPadding = horizontalInsets.calculateStartPadding(layoutDirection) + HomeLayoutConfig.shelfHorizontalPadding
            val endPadding = horizontalInsets.calculateEndPadding(layoutDirection) + HomeLayoutConfig.shelfHorizontalPadding
            val listState = rememberLazyListState(
                prefetchStrategy = remember { LazyListPrefetchStrategy(nestedPrefetchItemCount = 4) },
            )
            val columnHeight = TileHeight * TILES_PER_COLUMN + TileSpacing * (TILES_PER_COLUMN - 1)

            LazyRow(
                state = listState,
                flingBehavior = rememberSnapFlingBehavior(listState),
                contentPadding = PaddingValues(start = startPadding, end = endPadding),
                horizontalArrangement = Arrangement.spacedBy(HomeLayoutConfig.shelfSpacing),
                modifier = Modifier.fillMaxWidth().height(columnHeight),
            ) {
                itemsIndexed(
                    items = genreColumns,
                    key = { index, _ -> "genre_column_$index" },
                    contentType = { index, _ -> if (index == 0) "genre_column_first" else "genre_column" },
                ) { index, column ->
                    val columnModifier =
                        Modifier
                            .width(columnWidth)
                            .height(columnHeight)
                            .scrollReveal(revealState, "genre_column_$index")
                    if (index == 0) {
                        FirstGenreColumn(
                            source = source,
                            genres = column,
                            playlists = playlists,
                            isLoadingGenres = genres == null,
                            onSwap = {
                                source =
                                    if (source == GenreColumnSource.GENRES) GenreColumnSource.PLAYLISTS else GenreColumnSource.GENRES
                            },
                            onGenreClick = { navController.openGenre(it) },
                            onPlaylistClick = { navController.navigate(it.route) },
                            modifier = columnModifier,
                        )
                    } else {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(TileSpacing),
                            modifier = columnModifier,
                        ) {
                            column.forEach { genre ->
                                GenreTile(genre = genre, onClick = { navController.openGenre(genre) })
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun NavController.openGenre(genre: MoodAndGenres.Item) {
    val browseId = genre.endpoint.browseId.takeIf { it.isNotBlank() } ?: return
    navigate(buildYouTubeBrowseRoute(browseId, genre.endpoint.params))
}
