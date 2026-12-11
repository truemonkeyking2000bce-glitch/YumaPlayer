/*
 * YumaPlayer (2026) | Modified work by MuwMix
 * ArchiveTune (2026) | Original work by © Rukamori
 * GPL-3.0 License | Contributors: see git history
 */

package moe.rukamori.archivetune.ui.screens.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import kotlinx.coroutines.CoroutineScope
import moe.rukamori.archivetune.LocalPlayerAwareWindowInsets
import moe.rukamori.archivetune.R
import moe.rukamori.archivetune.constants.RecommendationBubbleMode
import moe.rukamori.archivetune.ui.motion.LocalScrollRevealState
import moe.rukamori.archivetune.ui.motion.revealOnScroll
import moe.rukamori.archivetune.ui.screens.home.foryou.ForYouContent
import moe.rukamori.archivetune.ui.screens.home.foryou.ForYouInlineCard
import moe.rukamori.archivetune.ui.screens.home.genres.GenreColumnsSection
import moe.rukamori.archivetune.ui.screens.home.layout.HomeBlock
import moe.rukamori.archivetune.ui.screens.home.layout.HomeLayout
import moe.rukamori.archivetune.constants.RecapDismissedYearKey
import moe.rukamori.archivetune.constants.SpotifyAccountAvatarUrlKey
import moe.rukamori.archivetune.constants.SpotifyAccountNameKey
import moe.rukamori.archivetune.home.HomeAction
import moe.rukamori.archivetune.home.HomeUiState
import moe.rukamori.archivetune.models.MediaMetadata
import moe.rukamori.archivetune.playback.PlayerConnection
import moe.rukamori.archivetune.ui.component.ExpressivePullToRefreshBox
import moe.rukamori.archivetune.ui.component.MenuState
import moe.rukamori.archivetune.ui.component.carousel.LocalHeroScrollProgress
import moe.rukamori.archivetune.ui.main.LocalDatabase
import moe.rukamori.archivetune.ui.scaffold.BindHeaderScroll
import moe.rukamori.archivetune.ui.screens.recap.RecapHomeEntryCard
import moe.rukamori.archivetune.ui.screens.recap.RecapHomeEntrySummary
import moe.rukamori.archivetune.ui.screens.recap.RecapRepository
import moe.rukamori.archivetune.ui.screens.recap.RecapStoryOverlay
import moe.rukamori.archivetune.ui.screens.recap.RecapTransitionState
import moe.rukamori.archivetune.ui.utils.SnapLayoutInfoProvider
import moe.rukamori.archivetune.utils.rememberPreference
import java.time.LocalDate

@OptIn(
    ExperimentalFoundationApi::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
internal fun HomeContent(
    uiState: HomeUiState,
    mediaMetadata: () -> MediaMetadata?,
    isPlaying: () -> Boolean,
    navController: NavController,
    playerConnection: PlayerConnection,
    menuState: MenuState,
    scope: CoroutineScope,
    lazyListState: LazyListState,
    forgottenFavoritesGridState: LazyGridState,
    onAction: (HomeAction) -> Unit,
    modifier: Modifier = Modifier,
    headerScrollConnection: NestedScrollConnection? = null,
    homeLayout: HomeLayout = HomeLayout.Default,
    recommendationBubbleMode: RecommendationBubbleMode = RecommendationBubbleMode.FLOATING,
    forYouContent: ForYouContent = ForYouContent.Empty,
) {
    val db = LocalDatabase.current
    val currentYear = remember { LocalDate.now().year }
    var dismissedYear by rememberPreference(RecapDismissedYearKey, 0)
    val (spotifyAvatarUrl) = rememberPreference(SpotifyAccountAvatarUrlKey, "")
    val (spotifyAccountName) = rememberPreference(SpotifyAccountNameKey, "")
    val effectiveRecapAvatar = uiState.accountImageUrl?.takeIf { it.isNotBlank() }
        ?: spotifyAvatarUrl.takeIf { it.isNotBlank() }
    val effectiveRecapName = uiState.accountName.takeIf { it.isNotBlank() } ?: spotifyAccountName
    var recapSummary by remember(currentYear) { mutableStateOf<RecapHomeEntrySummary?>(null) }

    LaunchedEffect(db, currentYear, dismissedYear) {
        recapSummary = if (dismissedYear == currentYear) {
            null
        } else {
            RecapRepository.homeEntrySummary(db, currentYear)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        ExpressivePullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = { onAction(HomeAction.Refresh) },
            modifier = Modifier.fillMaxSize(),
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val forgottenItemWidthFactor = if (maxWidth * 0.475f >= 320.dp) 0.475f else 0.9f
                val forgottenItemWidth = maxWidth.coerceAtMost(HomeFeedMaxWidth) * forgottenItemWidthFactor
                val forgottenSnapLayoutInfoProvider =
                    remember(forgottenFavoritesGridState, forgottenItemWidthFactor) {
                        SnapLayoutInfoProvider(
                            lazyGridState = forgottenFavoritesGridState,
                            positionInLayout = { layoutSize, itemSize ->
                                layoutSize * forgottenItemWidthFactor / 2f - itemSize / 2f
                            },
                        )
                    }

                val mediaContext =
                    remember(mediaMetadata, isPlaying, navController, playerConnection, menuState, scope) {
                        HomeFeedMediaContext(
                            mediaMetadata = mediaMetadata,
                            isPlaying = isPlaying,
                            navController = navController,
                            playerConnection = playerConnection,
                            menuState = menuState,
                            scope = scope,
                        )
                    }

                val isFilterActive = uiState.selectedChip != null
                val insetsPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues()
                val isHeroMode = uiState.quickPicksDisplayMode == moe.rukamori.archivetune.constants.QuickPicksDisplayMode.HERO
                val isHeroPresent = isHeroMode && !isFilterActive && uiState.quickPicks.isNotEmpty() && homeLayout.isVisible(HomeBlock.QUICK_PICKS)

                val headerScrollProgress = BindHeaderScroll(
                    connection = headerScrollConnection,
                    lazyListState = lazyListState,
                    hasCollapsibleHeader = isHeroPresent,
                    collapseDistance = 360.dp,
                    standardThreshold = 48.dp,
                )

                LazyColumn(
                    state = lazyListState,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        start = insetsPadding.calculateLeftPadding(LocalLayoutDirection.current),
                        top = if (isHeroPresent) 0.dp else insetsPadding.calculateTopPadding(),
                        end = insetsPadding.calculateRightPadding(LocalLayoutDirection.current),
                        bottom = insetsPadding.calculateBottomPadding(),
                    ),
                    modifier = Modifier
                        .widthIn(max = HomeFeedMaxWidth)
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
                ) {
                    if (uiState.quickPicksDisplayMode != moe.rukamori.archivetune.constants.QuickPicksDisplayMode.HERO) {
                        homeCategoryChipsSection(
                            uiState = uiState,
                            onAction = onAction,
                        )
                    }

                    val activeRecapSummary = if (!isFilterActive && dismissedYear != currentYear) recapSummary else null
                    val recapItem: () -> Unit = {
                        if (activeRecapSummary != null) {
                            item(
                                key = "home_recap_entry",
                                contentType = "recap_entry",
                            ) {
                                RecapHomeEntryCard(
                                    summary = activeRecapSummary,
                                    avatarUrl = effectiveRecapAvatar,
                                    onOpen = { cardBounds, avatarBounds ->
                                        RecapTransitionState.open(activeRecapSummary.year, cardBounds, avatarBounds)
                                    },
                                    onDismiss = { dismissedYear = currentYear },
                                    modifier = Modifier.animateItem().revealOnScroll("home_recap_entry"),
                                )
                            }
                        }
                    }
                    val quickPicksItem: () -> Unit = {
                        item(
                            key = "home_quick_picks",
                            contentType = "quick_picks",
                        ) {
                            CompositionLocalProvider(LocalHeroScrollProgress provides headerScrollProgress) {
                                QuickPicksSection(
                                    quickPicks = uiState.quickPicks,
                                    mediaMetadata = mediaMetadata,
                                    isPlaying = isPlaying,
                                    displayMode = uiState.quickPicksDisplayMode,
                                    navController = navController,
                                    playerConnection = playerConnection,
                                    menuState = menuState,
                                    modifier = Modifier.animateItem().revealOnScroll("home_quick_picks"),
                                )
                            }
                        }
                    }

                    // The Hero carousel doubles as the collapsing header, so it stays pinned on top.
                    if (isHeroPresent) {
                        quickPicksItem()
                        recapItem()
                    } else {
                        recapItem()
                    }

                    val blocks =
                        if (isFilterActive) {
                            homeLayout.visibleOrder.filter { it in HomeLayout.FilterableBlocks }
                        } else {
                            homeLayout.visibleOrder
                        }

                    blocks.forEach { block ->
                        when (block) {
                            HomeBlock.QUICK_PICKS -> {
                                // List mode's song columns became the genre columns; its songs now live in the
                                // "For you" bubble. With the bubble off, the song columns come back so Quick
                                // Picks are never unreachable.
                                val isListMode =
                                    uiState.quickPicksDisplayMode == moe.rukamori.archivetune.constants.QuickPicksDisplayMode.LIST
                                val showsSongs = !isListMode || recommendationBubbleMode == RecommendationBubbleMode.OFF
                                if (!isHeroPresent && uiState.quickPicks.isNotEmpty() && showsSongs) {
                                    quickPicksItem()
                                }
                            }

                            HomeBlock.GENRE_COLUMNS -> {
                                sectionSpacer("genre_columns")
                                item(
                                    key = "home_genre_columns",
                                    contentType = "genre_columns",
                                ) {
                                    GenreColumnsSection(
                                        accountPlaylists = uiState.accountPlaylists,
                                        navController = navController,
                                        revealState = LocalScrollRevealState.current,
                                        modifier = Modifier.animateItem().revealOnScroll("home_genre_columns"),
                                    )
                                }
                            }

                            HomeBlock.RECOMMENDATIONS -> {
                                if (recommendationBubbleMode == RecommendationBubbleMode.INLINE && !forYouContent.isEmpty) {
                                    sectionSpacer("for_you")
                                    item(
                                        key = "home_for_you",
                                        contentType = "for_you",
                                    ) {
                                        ForYouInlineCard(
                                            content = forYouContent,
                                            mediaMetadata = mediaMetadata,
                                            isPlaying = isPlaying,
                                            playerConnection = playerConnection,
                                            navController = navController,
                                            modifier = Modifier.animateItem().revealOnScroll("home_for_you"),
                                        )
                                    }
                                }
                            }

                            HomeBlock.COMMUNITY -> {
                                homeCommunitySection(
                                    uiState = uiState,
                                    mediaContext = mediaContext,
                                )
                            }

                            HomeBlock.SPEED_DIAL -> {
                                if (uiState.speedDialItems.isNotEmpty()) {
                                    sectionSpacer("speed_dial")
                                    item(
                                        key = "home_speed_dial_header",
                                        contentType = "section_header",
                                    ) {
                                        HomeSectionHeader(
                                            title = stringResource(R.string.speed_dial),
                                            modifier = Modifier.animateItem().revealOnScroll("home_speed_dial_header"),
                                        )
                                    }
                                    item(
                                        key = "home_speed_dial",
                                        contentType = "speed_dial",
                                    ) {
                                        SpeedDialSection(
                                            speedDialItems = uiState.speedDialItems,
                                            mediaMetadata = mediaMetadata,
                                            isPlaying = isPlaying,
                                            navController = navController,
                                            playerConnection = playerConnection,
                                            menuState = menuState,
                                            scope = scope,
                                            modifier = Modifier.animateItem().revealOnScroll("home_speed_dial"),
                                        )
                                    }
                                }
                            }

                            HomeBlock.KEEP_LISTENING -> {
                                if (uiState.keepListening.isNotEmpty()) {
                                    sectionSpacer("keep_listening")
                                    item(
                                        key = "home_keep_listening_header",
                                        contentType = "section_header",
                                    ) {
                                        HomeSectionHeader(
                                            title = stringResource(R.string.keep_listening),
                                            modifier = Modifier.animateItem().revealOnScroll("home_keep_listening_header"),
                                        )
                                    }
                                    item(
                                        key = "home_keep_listening",
                                        contentType = "media_shelf",
                                    ) {
                                        KeepListeningSection(
                                            keepListening = uiState.keepListening,
                                            mediaMetadata = mediaMetadata,
                                            isPlaying = isPlaying,
                                            navController = navController,
                                            playerConnection = playerConnection,
                                            menuState = menuState,
                                            scope = scope,
                                            modifier = Modifier.animateItem().revealOnScroll("home_keep_listening"),
                                        )
                                    }
                                }
                            }

                            HomeBlock.ACCOUNT_PLAYLISTS -> {
                                if (uiState.accountPlaylists.isNotEmpty()) {
                                    sectionSpacer("account_playlists")
                                    item(
                                        key = "home_account_playlists",
                                        contentType = "media_shelf",
                                    ) {
                                        Column(modifier = Modifier.animateItem().revealOnScroll("home_account_playlists")) {
                                            AccountPlaylistsTitle(
                                                accountName = uiState.accountName,
                                                accountImageUrl = uiState.accountImageUrl,
                                                onClick = { navController.navigate("account") },
                                            )
                                            AccountPlaylistsSection(
                                                accountPlaylists = uiState.accountPlaylists,
                                                mediaMetadata = mediaMetadata,
                                                isPlaying = isPlaying,
                                                navController = navController,
                                                playerConnection = playerConnection,
                                                menuState = menuState,
                                                scope = scope,
                                            )
                                        }
                                    }
                                }
                            }

                            HomeBlock.FORGOTTEN_FAVORITES -> {
                                homeForgottenFavoritesSection(
                                    uiState = uiState,
                                    mediaContext = mediaContext,
                                    forgottenItemWidth = forgottenItemWidth,
                                    forgottenFavoritesGridState = forgottenFavoritesGridState,
                                    forgottenSnapLayoutInfoProvider = forgottenSnapLayoutInfoProvider,
                                )
                            }

                            HomeBlock.SIMILAR -> {
                                homeSimilarRecommendationsSection(
                                    uiState = uiState,
                                    mediaContext = mediaContext,
                                )
                            }

                            HomeBlock.REMOTE_FEED -> {
                                homeRemoteSections(
                                    uiState = uiState,
                                    mediaContext = mediaContext,
                                )
                            }
                        }
                    }

                    homeLoadingMoreItem(
                        isLoadingMore = uiState.isLoadingMore,
                    )
                }
            }
        }

        if (RecapTransitionState.isOpen) {
            RecapStoryOverlay(
                targetYear = RecapTransitionState.targetYear,
                originBounds = RecapTransitionState.originBounds,
                avatarBounds = RecapTransitionState.avatarBounds,
                accountName = effectiveRecapName,
                accountImageUrl = effectiveRecapAvatar,
                onClose = { RecapTransitionState.close() },
            )
        }
    }
}
