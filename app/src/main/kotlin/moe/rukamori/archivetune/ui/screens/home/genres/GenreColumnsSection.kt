/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.ui.screens.home.genres

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import moe.rukamori.archivetune.LocalAnimationsDisabled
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
import moe.rukamori.archivetune.ui.theme.yumaClickable
import moe.rukamori.archivetune.utils.rememberEnumPreference

private const val TILES_PER_COLUMN = 3
private val TileHeight = 56.dp
private val TileSpacing = 8.dp
private val TileShape = RoundedCornerShape(16.dp)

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
            val listState = rememberLazyListState()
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

@Composable
private fun FirstGenreColumn(
    source: GenreColumnSource,
    genres: List<MoodAndGenres.Item>,
    playlists: List<GenreColumnPlaylist>,
    isLoadingGenres: Boolean,
    onSwap: () -> Unit,
    onGenreClick: (MoodAndGenres.Item) -> Unit,
    onPlaylistClick: (GenreColumnPlaylist) -> Unit,
    modifier: Modifier = Modifier,
) {
    val animationsDisabled = LocalAnimationsDisabled.current
    Column(
        verticalArrangement = Arrangement.spacedBy(TileSpacing),
        modifier = modifier,
    ) {
        // Crossfade only animates alpha, so swapping never re-measures the row.
        Crossfade(
            targetState = source,
            animationSpec = if (animationsDisabled) snap() else tween(durationMillis = 220),
            label = "genreColumnSource",
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { shown ->
            Column(verticalArrangement = Arrangement.spacedBy(TileSpacing), modifier = Modifier.fillMaxSize()) {
                when (shown) {
                    GenreColumnSource.GENRES -> {
                        if (isLoadingGenres) {
                            repeat(TILES_PER_COLUMN - 1) { PlaceholderTile() }
                        } else {
                            genres.forEach { genre -> GenreTile(genre = genre, onClick = { onGenreClick(genre) }) }
                        }
                    }

                    GenreColumnSource.PLAYLISTS -> {
                        if (playlists.isEmpty()) {
                            EmptyPlaylistsTile()
                        } else {
                            playlists.take(TILES_PER_COLUMN - 1).forEach { playlist ->
                                PlaylistTile(playlist = playlist, onClick = { onPlaylistClick(playlist) })
                            }
                        }
                    }
                }
            }
        }

        SwapControl(source = source, onSwap = onSwap)
    }
}

@Composable
private fun SwapControl(
    source: GenreColumnSource,
    onSwap: () -> Unit,
) {
    val label =
        stringResource(
            if (source == GenreColumnSource.GENRES) R.string.genre_column_swap_to_playlists else R.string.genre_column_swap_to_genres,
        )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier =
            Modifier
                .fillMaxWidth()
                .height(TileHeight)
                .clip(TileShape)
                .background(MaterialTheme.colorScheme.secondaryContainer)
                .semantics { role = Role.Switch }
                .yumaClickable(onClick = onSwap)
                .padding(horizontal = 10.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.sync),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun GenreTile(
    genre: MoodAndGenres.Item,
    onClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val base = remember(genre.stripeColor) { Color(genre.stripeColor) }
    // A static gradient: drawn once per frame the tile is on screen, no animated repaints.
    val brush =
        remember(base, colorScheme.surfaceContainerHighest) {
            Brush.horizontalGradient(
                listOf(base, lerp(base, colorScheme.surfaceContainerHighest, 0.55f)),
            )
        }
    val textColor = remember(base) { if (base.luminance() > 0.55f) Color(0xFF111111) else Color.White }
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier =
            Modifier
                .fillMaxWidth()
                .height(TileHeight)
                .clip(TileShape)
                .background(brush)
                .yumaClickable(onClick = onClick)
                .padding(horizontal = 14.dp),
    ) {
        Text(
            text = genre.title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PlaylistTile(
    playlist: GenreColumnPlaylist,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .fillMaxWidth()
                .height(TileHeight)
                .clip(TileShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .yumaClickable(onClick = onClick)
                .padding(6.dp),
    ) {
        Thumbnail(url = playlist.thumbnailUrl, size = TileHeight - 12.dp)
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = playlist.title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            playlist.songCount?.let { count ->
                Text(
                    text = pluralStringResource(R.plurals.n_song, count, count),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun Thumbnail(url: String?, size: Dp) {
    val shape = RoundedCornerShape(10.dp)
    if (url != null) {
        AsyncImage(
            model = url,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(size).clip(shape),
        )
    } else {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(size).clip(shape).background(MaterialTheme.colorScheme.secondaryContainer),
        ) {
            Icon(
                painter = painterResource(R.drawable.queue_music),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun PlaceholderTile() {
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(TileHeight)
                .clip(TileShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    )
}

@Composable
private fun EmptyPlaylistsTile() {
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                .fillMaxWidth()
                .height(TileHeight)
                .clip(TileShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Text(
            text = stringResource(R.string.genre_column_no_playlists),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
