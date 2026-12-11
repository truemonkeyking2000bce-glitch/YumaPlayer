/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.ui.screens.settings.customize.studio

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import moe.rukamori.archivetune.ui.component.YumaChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import moe.rukamori.archivetune.R
import moe.rukamori.archivetune.constants.SliderStyle
import moe.rukamori.archivetune.home.effects.BackgroundGradientPreset
import moe.rukamori.archivetune.mods.ModImage
import moe.rukamori.archivetune.ui.component.PreferenceGroupTitle
import moe.rukamori.archivetune.ui.mods.BackgroundSpec
import moe.rukamori.archivetune.ui.mods.BackgroundType
import moe.rukamori.archivetune.ui.mods.ModColors
import moe.rukamori.archivetune.ui.mods.PlaybarStyleSpec
import moe.rukamori.archivetune.ui.theme.yumaClickable
import kotlin.math.roundToInt

@Composable
internal fun BackgroundEditor(
    title: String,
    spec: BackgroundSpec,
    onChange: (BackgroundSpec) -> Unit,
    onPickImage: () -> Unit,
    onPickGif: () -> Unit,
) {
    PreferenceGroupTitle(title = title)
    ChipRow {
        listOf(
            BackgroundType.NONE to R.string.style_bg_none,
            BackgroundType.SOLID to R.string.style_bg_solid,
            BackgroundType.GRADIENT to R.string.style_bg_gradient,
            BackgroundType.IMAGE to R.string.style_bg_image,
            BackgroundType.GIF to R.string.style_bg_gif,
        ).forEach { (type, label) ->
            YumaChip(
                label = stringResource(label),
                selected = spec.type == type,
                onClick = {
                    when (type) {
                        BackgroundType.NONE -> onChange(BackgroundSpec())
                        BackgroundType.SOLID -> onChange(BackgroundSpec(BackgroundType.SOLID, colors = listOf(SwatchColors[11])))
                        BackgroundType.GRADIENT ->
                            onChange(BackgroundSpec(BackgroundType.GRADIENT, colors = BackgroundGradientPreset.MIDNIGHT.colors.map(ModColors::format)))
                        BackgroundType.IMAGE -> if (spec.type == BackgroundType.IMAGE) Unit else onPickImage()
                        BackgroundType.GIF -> if (spec.type == BackgroundType.GIF) Unit else onPickGif()
                    }
                },
            )
        }
    }
    when (spec.type) {
        BackgroundType.SOLID ->
            ColorPicker(R.string.style_bg_solid, spec.colors.firstOrNull(), allowTheme = false) { picked ->
                onChange(spec.copy(colors = listOfNotNull(picked)).sanitized())
            }
        BackgroundType.GRADIENT -> {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = ControlInset, vertical = 8.dp),
            ) {
                BackgroundGradientPreset.entries.forEach { preset ->
                    val hex = preset.colors.map(ModColors::format)
                    val selected = hex == spec.colors
                    val label = stringResource(preset.labelRes)
                    Box(
                        modifier =
                            Modifier
                                .size(width = 56.dp, height = 72.dp)
                                .border(if (selected) 3.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                                .padding(3.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(Brush.verticalGradient(preset.colors))
                                .semantics {
                                    contentDescription = label
                                    role = Role.RadioButton
                                    this.selected = selected
                                }.yumaClickable(onClick = { onChange(spec.copy(colors = hex)) }),
                    )
                }
            }
        }
        BackgroundType.IMAGE, BackgroundType.GIF -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(horizontal = ControlInset, vertical = 8.dp),
            ) {
                ModImage(ref = spec.asset, modifier = Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)))
                Spacer(Modifier.width(12.dp))
                FilledTonalButton(onClick = if (spec.type == BackgroundType.GIF) onPickGif else onPickImage) {
                    Text(stringResource(R.string.style_change_file))
                }
            }
            LabeledSlider(R.string.style_dim, spec.dim, 0f..0.9f, valueText = "${(spec.dim * 100).roundToInt()}%") {
                onChange(spec.copy(dim = it))
            }
        }
        BackgroundType.NONE -> Unit
    }
}

@Composable
internal fun PlaybarTab(
    spec: PlaybarStyleSpec,
    onChange: (PlaybarStyleSpec) -> Unit,
    onPick: (StudioAssetTarget) -> Unit,
) {
    BackgroundEditor(
        title = stringResource(R.string.style_background_playbar),
        spec = spec.background,
        onChange = { onChange(spec.copy(background = it)) },
        onPickImage = { onPick(StudioAssetTarget.PLAYBAR_IMAGE) },
        onPickGif = { onPick(StudioAssetTarget.PLAYBAR_GIF) },
    )
    PreferenceGroupTitle(title = stringResource(R.string.style_slider_style))
    ChipRow {
        YumaChip(label = stringResource(R.string.style_use_my_setting), selected = spec.sliderStyle == null, onClick = { onChange(spec.copy(sliderStyle = null)) })
        SliderStyle.entries.forEach { style ->
            YumaChip(label = style.name, selected = spec.sliderStyle == style.name, onClick = { onChange(spec.copy(sliderStyle = style.name)) })
        }
    }
    ColorPicker(R.string.style_progress_color, spec.progressColor) { onChange(spec.copy(progressColor = it)) }
    LabeledSlider(R.string.style_thickness, spec.thickness, 0.75f..2f, valueText = "×%.2f".format(spec.thickness)) {
        onChange(spec.copy(thickness = it))
    }
    GifSlot(R.string.style_thumb_gif, spec.thumbGif, onPick = { onPick(StudioAssetTarget.THUMB) }, onRemove = { onChange(spec.copy(thumbGif = null)) })
    GifSlot(R.string.style_decoration_gif, spec.decorationGif, onPick = { onPick(StudioAssetTarget.DECORATION) }, onRemove = { onChange(spec.copy(decorationGif = null)) })
}

@Composable
private fun GifSlot(
    titleRes: Int,
    ref: String?,
    onPick: () -> Unit,
    onRemove: () -> Unit,
) {
    PreferenceGroupTitle(title = stringResource(titleRes))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(horizontal = ControlInset, vertical = 4.dp),
    ) {
        if (ref != null) {
            ModImage(ref = ref, modifier = Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)))
            Spacer(Modifier.width(12.dp))
        }
        FilledTonalButton(onClick = onPick) {
            Text(stringResource(if (ref == null) R.string.style_pick_file else R.string.style_change_file))
        }
        if (ref != null) {
            Spacer(Modifier.width(8.dp))
            TextButton(onClick = onRemove) { Text(stringResource(R.string.style_remove)) }
        }
    }
}
