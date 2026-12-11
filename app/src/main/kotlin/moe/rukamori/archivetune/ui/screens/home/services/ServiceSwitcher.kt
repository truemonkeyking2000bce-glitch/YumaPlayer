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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import moe.rukamori.archivetune.LocalAnimationsDisabled
import moe.rukamori.archivetune.LocalPlayerAwareWindowInsets
import moe.rukamori.archivetune.R
import moe.rukamori.archivetune.ui.theme.yumaClickable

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

@Immutable
internal data class ServiceSwitcherState(
    val services: List<MusicService>,
    val active: MusicService,
) {
    companion object {
        /**
         * Spotify is only offered once connected. LOCAL is never "active" on Home: it opens the on-device
         * library instead of replacing the feed.
         */
        fun resolve(
            spotifyConnected: Boolean,
            useSpotifyHome: Boolean,
        ): ServiceSwitcherState {
            val services =
                buildList {
                    add(MusicService.YOUTUBE_MUSIC)
                    if (spotifyConnected) add(MusicService.SPOTIFY)
                    add(MusicService.LOCAL)
                }
            val active = if (spotifyConnected && useSpotifyHome) MusicService.SPOTIFY else MusicService.YOUTUBE_MUSIC
            return ServiceSwitcherState(services, active)
        }
    }
}

private val SwitcherBarHeight = 52.dp
private val SwitcherVerticalMargin = 6.dp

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
                if (service == MusicService.LOCAL) onOpenLocal() else onSelectHomeService(service)
            },
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = baseInsets.asPaddingValues().calculateBottomPadding() + SwitcherVerticalMargin),
        )
    }
}

/**
 * Pressable, horizontally swipeable service bar. The active-service highlight is drawn in the draw phase
 * and slides with an animated x/width, so switching never re-measures the row.
 */
@Composable
internal fun ServiceSwitcherBar(
    state: ServiceSwitcherState,
    onSelect: (MusicService) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val animationsDisabled = LocalAnimationsDisabled.current
    val itemBounds = remember { mutableStateMapOf<MusicService, Pair<Float, Float>>() }
    val indicatorX = remember { Animatable(0f) }
    val indicatorWidth = remember { Animatable(0f) }
    val activeBounds = itemBounds[state.active]

    LaunchedEffect(activeBounds, animationsDisabled) {
        val (x, width) = activeBounds ?: return@LaunchedEffect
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

    val barLabel = stringResource(R.string.service_switcher_label)
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .padding(horizontal = 16.dp)
                .height(SwitcherBarHeight)
                .clip(CircleShape)
                // Opaque-ish solid surface instead of a backdrop blur: no per-frame blur over the feed.
                .background(colorScheme.surfaceContainerHigh.copy(alpha = 0.96f))
                .border(1.dp, colorScheme.outlineVariant.copy(alpha = 0.5f), CircleShape)
                .semantics { contentDescription = barLabel },
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier =
                Modifier
                    .horizontalScroll(rememberScrollState())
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
                val isActive = service == state.active
                ServicePill(
                    service = service,
                    isActive = isActive,
                    onClick = { onSelect(service) },
                    modifier =
                        Modifier.onPlaced { coordinates ->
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
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val contentColor = if (isActive) colorScheme.onSecondaryContainer else colorScheme.onSurfaceVariant
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            modifier
                .height(SwitcherBarHeight - 8.dp)
                .clip(RoundedCornerShape(50))
                .semantics {
                    role = Role.Tab
                    selected = isActive
                }
                .yumaClickable(onClick = onClick)
                .padding(horizontal = 14.dp),
    ) {
        if (service.isBrandBitmap) {
            Image(
                painter = painterResource(service.iconRes),
                contentDescription = null,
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
        Spacer(Modifier.width(8.dp))
        Text(
            text = stringResource(service.labelRes),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
        )
    }
}
