/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.ui.screens.settings.customize.studio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import moe.rukamori.archivetune.LocalAnimationIntensity
import moe.rukamori.archivetune.R
import moe.rukamori.archivetune.ui.mods.ModStyle
import moe.rukamori.archivetune.ui.screens.settings.components.playerAwareBottomInset
import moe.rukamori.archivetune.ui.settings.SettingsDimensions

/** Preview, apply/turn-off row, tabs and the selected tab's editor. */
@Composable
internal fun StudioBody(
    state: StyleStudioUiState,
    topPadding: Dp,
    onIntent: (StyleStudioUiIntent) -> Unit,
    onPickAsset: (StudioAssetTarget) -> Unit,
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val draft = state.draft
    val edit: (ModStyle) -> Unit = { onIntent(StyleStudioUiIntent.EditDraft(it)) }

    Column(modifier = Modifier.fillMaxSize().padding(top = topPadding)) {
        StylePreview(draft = draft, modifier = Modifier.padding(horizontal = SettingsDimensions.ScreenHorizontalPadding))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SettingsDimensions.SpaceS),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SettingsDimensions.ScreenHorizontalPadding, vertical = SettingsDimensions.RowVerticalPadding),
        ) {
            Text(
                text =
                    state.activeStyleName?.let { name ->
                        stringResource(R.string.style_studio_active_badge, name.ifBlank { stringResource(R.string.mods_untitled_style) })
                    } ?: stringResource(R.string.style_studio_off_badge),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(
                onClick = { onIntent(StyleStudioUiIntent.TurnOff) },
                enabled = state.activeStyleName != null && !state.isBusy,
            ) { Text(stringResource(R.string.style_studio_turn_off)) }
            Button(
                onClick = { onIntent(StyleStudioUiIntent.Apply) },
                enabled = !state.isBusy,
            ) { Text(stringResource(R.string.style_studio_apply)) }
        }

        PrimaryScrollableTabRow(selectedTabIndex = tab, edgePadding = SettingsDimensions.SpaceM) {
            StudioTab.entries.forEachIndexed { index, studioTab ->
                Tab(
                    selected = tab == index,
                    onClick = { tab = index },
                    text = { Text(stringResource(studioTab.labelRes)) },
                )
            }
        }

        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = playerAwareBottomInset() + SettingsDimensions.ScreenBottomPadding),
        ) {
            when (StudioTab.entries[tab]) {
                StudioTab.PRESETS ->
                    PresetsTab(
                        draft = draft,
                        presets = state.presets,
                        onPick = edit,
                        onDelete = { onIntent(StyleStudioUiIntent.DeletePreset(it.name)) },
                    )
                StudioTab.LYRICS ->
                    LyricsTab(draft.lyrics, onChange = { edit(draft.copy(lyrics = it)) }, onPickFont = { onPickAsset(StudioAssetTarget.FONT) })
                StudioTab.COLORS -> ColorsTab(draft.lyrics, onChange = { edit(draft.copy(lyrics = it)) })
                StudioTab.MOTION -> MotionTab(draft.lyrics, LocalAnimationIntensity.current, onChange = { edit(draft.copy(lyrics = it)) })
                StudioTab.BACKGROUND ->
                    BackgroundEditor(
                        title = stringResource(R.string.style_background_lyrics),
                        spec = draft.lyrics.background,
                        onChange = { edit(draft.copy(lyrics = draft.lyrics.copy(background = it))) },
                        onPickImage = { onPickAsset(StudioAssetTarget.LYRICS_IMAGE) },
                        onPickGif = { onPickAsset(StudioAssetTarget.LYRICS_GIF) },
                    )
                StudioTab.PLAYBAR -> PlaybarTab(draft.playbar, onChange = { edit(draft.copy(playbar = it)) }, onPick = onPickAsset)
            }
        }
    }
}
