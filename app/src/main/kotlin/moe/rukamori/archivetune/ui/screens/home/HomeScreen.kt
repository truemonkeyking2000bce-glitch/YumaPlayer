/*
 * YumaPlayer (2026) | Modified work by MuwMix
 * ArchiveTune (2026) | Original work by © Rukamori
 * GPL-3.0 License | Contributors: see git history
 */

package moe.rukamori.archivetune.ui.screens.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import moe.rukamori.archivetune.ui.main.LocalPlayerConnection
import moe.rukamori.archivetune.R
import moe.rukamori.archivetune.home.HomeAction
import moe.rukamori.archivetune.home.HomeScreenState
import moe.rukamori.archivetune.ui.component.LocalMenuState
import moe.rukamori.archivetune.ui.screens.home.HomeContent
import moe.rukamori.archivetune.ui.screens.home.HomeStatePane
import moe.rukamori.archivetune.home.HomeViewModel
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.setValue
import moe.rukamori.archivetune.LocalPlayerAwareWindowInsets
import moe.rukamori.archivetune.constants.HomeHiddenBlocksKey
import moe.rukamori.archivetune.constants.HomeLayoutOrderKey
import moe.rukamori.archivetune.constants.RecommendationBubbleMode
import moe.rukamori.archivetune.constants.RecommendationBubbleModeKey
import moe.rukamori.archivetune.ui.motion.LocalScrollRevealState
import moe.rukamori.archivetune.ui.motion.rememberScrollRevealState
import moe.rukamori.archivetune.ui.screens.home.foryou.ForYouBubbleScrollState
import moe.rukamori.archivetune.ui.screens.home.foryou.ForYouFloatingBubble
import moe.rukamori.archivetune.ui.screens.home.foryou.rememberForYouActions
import moe.rukamori.archivetune.ui.screens.home.foryou.rememberForYouContent
import moe.rukamori.archivetune.ui.screens.home.layout.HomeLayout
import moe.rukamori.archivetune.utils.rememberEnumPreference
import moe.rukamori.archivetune.utils.rememberPreference

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    navController: NavController,
    headerScrollConnection: NestedScrollConnection? = null,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val playerConnection = LocalPlayerConnection.current ?: return
    val menuState = LocalMenuState.current

    val screenState by viewModel.screenState.collectAsStateWithLifecycle()
    val isPlayingState = playerConnection.isPlaying.collectAsStateWithLifecycle()
    val mediaMetadataState = playerConnection.mediaMetadata.collectAsStateWithLifecycle()
    val isPlayingProvider = remember(isPlayingState) { { isPlayingState.value } }
    val mediaMetadataProvider = remember(mediaMetadataState) { { mediaMetadataState.value } }

    val lazyListState = rememberLazyListState()
    val revealState = rememberScrollRevealState()
    val bubbleScrollState = remember { ForYouBubbleScrollState() }
    val (storedLayoutOrder) = rememberPreference(HomeLayoutOrderKey, "")
    val (storedHiddenBlocks) = rememberPreference(HomeHiddenBlocksKey, "")
    val homeLayout = remember(storedLayoutOrder, storedHiddenBlocks) {
        HomeLayout.parse(storedLayoutOrder, storedHiddenBlocks)
    }
    var bubbleMode by rememberEnumPreference(RecommendationBubbleModeKey, RecommendationBubbleMode.FLOATING)
    val forgottenFavoritesGridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val homeBackStackEntry = remember(lifecycleOwner, navController) {
        lifecycleOwner as? NavBackStackEntry ?: navController.currentBackStackEntry
    }

    LaunchedEffect(homeBackStackEntry) {
        val handle = homeBackStackEntry?.savedStateHandle ?: return@LaunchedEffect
        handle.getStateFlow("scrollToTop", false).collect { shouldScroll ->
            if (shouldScroll) {
                lazyListState.animateScrollToItem(0)
                handle["scrollToTop"] = false
            }
        }
    }

    val successState = screenState as? HomeScreenState.Success
    val uiState = successState?.uiState
    val selectedChip = uiState?.selectedChip

    LaunchedEffect(uiState?.homePage?.continuation) {
        val continuation = uiState?.homePage?.continuation ?: return@LaunchedEffect
        snapshotFlow {
            val layoutInfo = lazyListState.layoutInfo
            val lastVisibleIndex = layoutInfo.visibleItemsInfo.lastOrNull()?.index
            lastVisibleIndex != null && lastVisibleIndex >= layoutInfo.totalItemsCount - 3
        }.collect { shouldLoadMore ->
            if (shouldLoadMore) {
                viewModel.onAction(HomeAction.LoadMore(continuation))
            }
        }
    }

    LaunchedEffect(uiState?.forgottenFavorites) {
        if (uiState != null) {
            forgottenFavoritesGridState.scrollToItem(0)
        }
    }

    if (selectedChip != null) {
        BackHandler {
            viewModel.onAction(HomeAction.SelectChip(selectedChip))
        }
    }

    LaunchedEffect(uiState?.showCategoryChips, selectedChip) {
        if (uiState?.showCategoryChips == false && selectedChip != null) {
            viewModel.onAction(HomeAction.SelectChip(selectedChip))
        }
    }

    // Attach the shell's floating-header connection inside this screen (Step 2b) so
    // Home's scroll/fling writes Home's own header state and can't leak into another
    // route's header. Bubbling reaches this ancestor Box before any shell connection.
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .then(
                    if (headerScrollConnection != null) {
                        Modifier.nestedScroll(headerScrollConnection)
                    } else {
                        Modifier
                    },
                )
                // Observe-only connections (never consume): fling speed for scroll-in skipping, and
                // scroll direction for hiding the floating bubble.
                .nestedScroll(revealState.nestedScrollConnection)
                .nestedScroll(bubbleScrollState.nestedScrollConnection),
    ) {
        when (val state = screenState) {
            HomeScreenState.Loading -> {
                HomeStatePane(
                    iconResId = null,
                    messageResId = null,
                    showLoadingIndicator = true,
                )
            }

            HomeScreenState.Empty -> {
                HomeStatePane(
                    iconResId = R.drawable.music_note,
                    messageResId = R.string.no_results_found,
                    actionResId = R.string.retry,
                    onAction = { viewModel.onAction(HomeAction.Refresh) },
                )
            }

            is HomeScreenState.Error -> {
                HomeStatePane(
                    iconResId = R.drawable.ic_about,
                    messageResId = state.messageResId,
                    actionResId = R.string.retry,
                    onAction = { viewModel.onAction(HomeAction.Refresh) },
                )
            }

            is HomeScreenState.Success -> {
                val forYouContent =
                    rememberForYouContent(
                        quickPicks = state.uiState.quickPicks,
                        similarRecommendations = state.uiState.similarRecommendations,
                    )
                val forYouActions =
                    rememberForYouActions(
                        mediaMetadata = mediaMetadataProvider,
                        isPlaying = isPlayingProvider,
                        playerConnection = playerConnection,
                        navController = navController,
                    )
                CompositionLocalProvider(LocalScrollRevealState provides revealState) {
                    HomeContent(
                        uiState = state.uiState,
                        mediaMetadata = mediaMetadataProvider,
                        isPlaying = isPlayingProvider,
                        navController = navController,
                        playerConnection = playerConnection,
                        menuState = menuState,
                        scope = scope,
                        lazyListState = lazyListState,
                        forgottenFavoritesGridState = forgottenFavoritesGridState,
                        onAction = viewModel::onAction,
                        headerScrollConnection = headerScrollConnection,
                        homeLayout = homeLayout,
                        recommendationBubbleMode = bubbleMode,
                        forYouContent = forYouContent,
                        forYouActions = forYouActions,
                    )
                }

                if (bubbleMode == RecommendationBubbleMode.FLOATING && state.uiState.selectedChip == null) {
                    ForYouFloatingBubble(
                        content = forYouContent,
                        scrollState = bubbleScrollState,
                        bottomInset = LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding(),
                        actions = forYouActions,
                        onHideBubble = { bubbleMode = RecommendationBubbleMode.OFF },
                    )
                }
            }
        }
    }
}
