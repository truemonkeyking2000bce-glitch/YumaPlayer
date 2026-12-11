/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.ui.screens.home.foryou

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import moe.rukamori.archivetune.LocalAnimationsDisabled
import moe.rukamori.archivetune.R
import moe.rukamori.archivetune.extensions.toMediaItem
import moe.rukamori.archivetune.extensions.togglePlayPause
import moe.rukamori.archivetune.models.MediaMetadata
import moe.rukamori.archivetune.models.toMediaMetadata
import moe.rukamori.archivetune.playback.PlayerConnection
import moe.rukamori.archivetune.playback.queues.ListQueue
import moe.rukamori.archivetune.playback.queues.YouTubeQueue
import moe.rukamori.archivetune.ui.theme.LocalAccentFontFamily
import moe.rukamori.archivetune.ui.theme.yumaClickable
import kotlin.math.abs

private val OrbSize = 60.dp
private val OrbMargin = 16.dp
private val PanelShape = RoundedCornerShape(28.dp)
private val SongCardWidth = 112.dp
private val ArtistSize = 68.dp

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
    mediaMetadata: () -> MediaMetadata?,
    isPlaying: () -> Boolean,
    playerConnection: PlayerConnection,
    navController: NavController,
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
                        shape = PanelShape
                        clip = true
                    }
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            ForYouPanelBody(
                content = content,
                mediaMetadata = mediaMetadata,
                isPlaying = isPlaying,
                playerConnection = playerConnection,
                navController = navController,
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

/** The "For you" bubble rendered as a card inside the feed (the non-floating presentation). */
@Composable
internal fun ForYouInlineCard(
    content: ForYouContent,
    mediaMetadata: () -> MediaMetadata?,
    isPlaying: () -> Boolean,
    playerConnection: PlayerConnection,
    navController: NavController,
    modifier: Modifier = Modifier,
) {
    if (content.isEmpty) return
    Box(
        modifier =
            modifier
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .fillMaxWidth()
                .clip(PanelShape)
                .background(MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        ForYouPanelBody(
            content = content,
            mediaMetadata = mediaMetadata,
            isPlaying = isPlaying,
            playerConnection = playerConnection,
            navController = navController,
            trailing = {},
            onNavigate = {},
        )
    }
}

@Composable
private fun ForYouPanelBody(
    content: ForYouContent,
    mediaMetadata: () -> MediaMetadata?,
    isPlaying: () -> Boolean,
    playerConnection: PlayerConnection,
    navController: NavController,
    trailing: @Composable () -> Unit,
    onNavigate: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 6.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
            ) {
                Icon(
                    painter = painterResource(R.drawable.auto_awesome),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.for_you_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = LocalAccentFontFamily.current,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.for_you_subtitle),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            trailing()
        }

        if (content.songs.isNotEmpty()) {
            SubHeader(stringResource(R.string.for_you_songs))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(content.songs, key = { "for_you_song_${it.id}" }, contentType = { "for_you_song" }) { song ->
                    SongCard(
                        song = song,
                        isActive = { mediaMetadata()?.id == song.id },
                        isPlaying = isPlaying,
                        onClick = { playerConnection.playForYouSong(song, mediaMetadata()?.id) },
                    )
                }
            }
        }

        if (content.artists.isNotEmpty()) {
            SubHeader(stringResource(R.string.for_you_artists))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(content.artists, key = { "for_you_artist_${it.id}" }, contentType = { "for_you_artist" }) { artist ->
                    ArtistBubble(
                        artist = artist,
                        onClick = {
                            onNavigate()
                            navController.navigate("artist/${artist.id}")
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SubHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 18.dp, top = 12.dp, bottom = 8.dp),
    )
}

@Composable
private fun SongCard(
    song: ForYouSong,
    isActive: () -> Boolean,
    isPlaying: () -> Boolean,
    onClick: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .width(SongCardWidth)
                .yumaClickable(onClick = onClick),
    ) {
        Box(
            modifier =
                Modifier
                    .size(SongCardWidth)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            AsyncImage(
                model = song.thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (isActive()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier =
                        Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                ) {
                    Icon(
                        painter = painterResource(if (isPlaying()) R.drawable.pause else R.drawable.play),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = song.title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = song.subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ArtistBubble(
    artist: ForYouArtist,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(ArtistSize + 8.dp).yumaClickable(onClick = onClick),
    ) {
        AsyncImage(
            model = artist.thumbnailUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier =
                Modifier
                    .size(ArtistSize)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = artist.name,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            textAlign = TextAlign.Center,
            overflow = TextOverflow.Ellipsis,
        )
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
