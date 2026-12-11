/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.ui.screens.settings.customize

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import moe.rukamori.archivetune.ui.component.YumaGooSwitch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import moe.rukamori.archivetune.LocalAnimationsDisabled
import moe.rukamori.archivetune.R
import moe.rukamori.archivetune.constants.HomeHiddenBlocksKey
import moe.rukamori.archivetune.constants.HomeLayoutOrderKey
import moe.rukamori.archivetune.constants.QuickPicksDisplayMode
import moe.rukamori.archivetune.constants.QuickPicksDisplayModeKey
import moe.rukamori.archivetune.ui.haptics.rememberYumaHaptics
import moe.rukamori.archivetune.ui.screens.home.layout.HomeBlock
import moe.rukamori.archivetune.ui.screens.home.layout.HomeLayout
import moe.rukamori.archivetune.ui.screens.settings.components.YumaSettingsScaffold
import moe.rukamori.archivetune.ui.screens.settings.components.playerAwareBottomInset
import moe.rukamori.archivetune.ui.settings.SettingsDimensions
import moe.rukamori.archivetune.ui.utils.backToMain
import moe.rukamori.archivetune.utils.PreferenceStore
import moe.rukamori.archivetune.utils.dataStore
import moe.rukamori.archivetune.utils.rememberEnumPreference
import moe.rukamori.archivetune.utils.rememberPreference
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

private const val HEADER_ITEMS = 1

/** Drag to reorder Home blocks, switch them on or off; saved to preferences as soon as a change settles. */
@Composable
fun HomeLayoutEditorScreen(navController: NavController) {
    val context = LocalContext.current
    val haptics = rememberYumaHaptics()
    val animationsDisabled = LocalAnimationsDisabled.current
    val (storedOrder) = rememberPreference(HomeLayoutOrderKey, "")
    val (storedHidden) = rememberPreference(HomeHiddenBlocksKey, "")
    val displayMode by rememberEnumPreference(QuickPicksDisplayModeKey, QuickPicksDisplayMode.HERO)

    var layout by remember { mutableStateOf(HomeLayout.parse(storedOrder, storedHidden)) }
    var isDragging by remember { mutableStateOf(false) }

    // Pick up the stored value once it loads (and external changes), but never mid-drag.
    LaunchedEffect(storedOrder, storedHidden) {
        if (!isDragging) layout = HomeLayout.parse(storedOrder, storedHidden)
    }

    fun persist(updated: HomeLayout) {
        layout = updated
        PreferenceStore.launchEdit(context.dataStore) {
            this[HomeLayoutOrderKey] = updated.serializeOrder()
            this[HomeHiddenBlocksKey] = updated.serializeHidden()
        }
    }

    val listState = rememberLazyListState()
    val reorderState =
        rememberReorderableLazyListState(lazyListState = listState) { from, to ->
            layout = layout.move(from.index - HEADER_ITEMS, to.index - HEADER_ITEMS)
        }

    YumaSettingsScaffold(
        title = { Text(stringResource(R.string.settings_edit_home_layout)) },
        onBackClick = navController::navigateUp,
        onBackLongClick = navController::backToMain,
        scrollable = false,
        actions = {
            TextButton(onClick = { persist(HomeLayout.Default) }) {
                Text(stringResource(R.string.home_layout_reset))
            }
        },
    ) { padding ->
        LazyColumn(
            state = listState,
            contentPadding =
                PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = padding.calculateTopPadding() + 8.dp,
                    bottom = SettingsDimensions.ScreenBottomPadding + playerAwareBottomInset(),
                ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "home_layout_hint", contentType = "hint") {
                Text(
                    text = stringResource(R.string.home_layout_drag_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                )
            }

            itemsIndexed(layout.order, key = { _, block -> block.id }, contentType = { _, _ -> "home_block" }) { index, block ->
                ReorderableItem(
                    state = reorderState,
                    key = block.id,
                    modifier = if (reorderState.isAnyItemDragging || animationsDisabled) Modifier else Modifier.animateItem(),
                ) { itemDragging ->
                    val lift by animateFloatAsState(
                        targetValue = if (itemDragging && !animationsDisabled) 1f else 0f,
                        label = "homeLayoutLift",
                    )
                    val moveUpLabel = stringResource(R.string.home_layout_move_up)
                    val moveDownLabel = stringResource(R.string.home_layout_move_down)
                    val pinnedNote =
                        if (block == HomeBlock.QUICK_PICKS && displayMode == QuickPicksDisplayMode.HERO) {
                            stringResource(R.string.home_layout_hero_pinned)
                        } else {
                            null
                        }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                // Lift is drawn on the layer (scale + elevation), never via layout.
                                .graphicsLayer {
                                    val scale = 1f + 0.02f * lift
                                    scaleX = scale
                                    scaleY = scale
                                    shadowElevation = 8.dp.toPx() * lift
                                    shape = RoundedCornerShape(20.dp)
                                    clip = true
                                }
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .semantics {
                                    customActions =
                                        listOf(
                                            CustomAccessibilityAction(moveUpLabel) {
                                                val moved = layout.move(index, index - 1)
                                                persist(moved)
                                                moved != layout
                                            },
                                            CustomAccessibilityAction(moveDownLabel) {
                                                val moved = layout.move(index, index + 1)
                                                persist(moved)
                                                moved != layout
                                            },
                                        )
                                }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                    ) {
                        IconButton(
                            onClick = {},
                            modifier =
                                Modifier.draggableHandle(
                                    onDragStarted = {
                                        isDragging = true
                                        haptics.longPress()
                                    },
                                    onDragStopped = {
                                        isDragging = false
                                        persist(layout)
                                    },
                                ),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.drag_handle),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(block.titleRes),
                                style = MaterialTheme.typography.titleSmall,
                                color =
                                    if (layout.isVisible(block)) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                            )
                            if (pinnedNote != null) {
                                Text(
                                    text = pinnedNote,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        YumaGooSwitch(
                            checked = layout.isVisible(block),
                            onCheckedChange = { visible -> persist(layout.withVisibility(block, visible)) },
                            modifier = Modifier.padding(end = 4.dp),
                        )
                    }
                }
            }
        }
    }
}
