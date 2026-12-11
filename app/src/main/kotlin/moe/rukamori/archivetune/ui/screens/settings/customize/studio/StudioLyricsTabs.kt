/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.ui.screens.settings.customize.studio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import moe.rukamori.archivetune.ui.component.YumaChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import moe.rukamori.archivetune.R
import moe.rukamori.archivetune.constants.AnimationIntensity
import moe.rukamori.archivetune.ui.component.PreferenceGroupTitle
import moe.rukamori.archivetune.ui.mods.FontSource
import moe.rukamori.archivetune.ui.mods.FontSpec
import moe.rukamori.archivetune.ui.mods.LyricsAlign
import moe.rukamori.archivetune.ui.mods.LyricsPresentation
import moe.rukamori.archivetune.ui.mods.LyricsStyleSpec
import moe.rukamori.archivetune.ui.theme.yumaClickable
import kotlin.math.roundToInt

internal fun LyricsPresentation.labelRes(): Int =
    when (this) {
        LyricsPresentation.CLASSIC -> R.string.style_presentation_classic
        LyricsPresentation.KARAOKE -> R.string.style_presentation_karaoke
        LyricsPresentation.FOCUS -> R.string.style_presentation_focus
        LyricsPresentation.TYPEWRITER -> R.string.style_presentation_typewriter
        LyricsPresentation.GLOW_PULSE -> R.string.style_presentation_glow_pulse
        LyricsPresentation.MINIMAL -> R.string.style_presentation_minimal
    }

private fun LyricsPresentation.descriptionRes(): Int =
    when (this) {
        LyricsPresentation.CLASSIC -> R.string.style_presentation_classic_desc
        LyricsPresentation.KARAOKE -> R.string.style_presentation_karaoke_desc
        LyricsPresentation.FOCUS -> R.string.style_presentation_focus_desc
        LyricsPresentation.TYPEWRITER -> R.string.style_presentation_typewriter_desc
        LyricsPresentation.GLOW_PULSE -> R.string.style_presentation_glow_pulse_desc
        LyricsPresentation.MINIMAL -> R.string.style_presentation_minimal_desc
    }

@Composable
internal fun LyricsTab(
    spec: LyricsStyleSpec,
    onChange: (LyricsStyleSpec) -> Unit,
    onPickFont: () -> Unit,
) {
    PreferenceGroupTitle(title = stringResource(R.string.style_presentation))
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        LyricsPresentation.entries.forEach { mode ->
            val selected = spec.presentation == mode
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
                        .semantics {
                            role = Role.RadioButton
                            this.selected = selected
                        }
                        .yumaClickable(onClick = { onChange(spec.copy(presentation = mode)) })
                        .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(mode.labelRes()), style = MaterialTheme.typography.titleSmall, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                    Text(stringResource(mode.descriptionRes()), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (selected) Icon(painterResource(R.drawable.check), contentDescription = null)
            }
        }
    }

    PreferenceGroupTitle(title = stringResource(R.string.style_font))
    ChipRow {
        listOf(
            FontSource.APP to R.string.style_font_app,
            FontSource.SANS to R.string.style_font_sans,
            FontSource.SERIF to R.string.style_font_serif,
            FontSource.MONO to R.string.style_font_mono,
        ).forEach { (source, label) ->
            YumaChip(
                label = stringResource(label),
                selected = spec.font.source == source,
                onClick = { onChange(spec.copy(font = FontSpec(source))) },
            )
        }
        YumaChip(
            label = stringResource(R.string.style_font_custom),
            selected = spec.font.source == FontSource.ASSET,
            onClick = onPickFont,
        )
    }

    LabeledSlider(R.string.style_size, spec.sizeScale, 0.6f..1.6f, valueText = "×%.2f".format(spec.sizeScale)) {
        onChange(spec.copy(sizeScale = it))
    }
    LabeledSlider(R.string.style_weight, spec.weight.toFloat(), 300f..900f, valueText = spec.weight.toString()) {
        onChange(spec.copy(weight = (it / 100f).roundToInt() * 100))
    }
    OptionalSlider(
        titleRes = R.string.style_line_spacing,
        value = spec.lineSpacing,
        range = 1f..2f,
        defaultWhenEnabled = 1.333f,
        format = { "%.2f".format(it) },
        onChange = { onChange(spec.copy(lineSpacing = it)) },
    )

    PreferenceGroupTitle(title = stringResource(R.string.style_alignment))
    ChipRow {
        listOf(
            LyricsAlign.AUTO to R.string.style_align_auto,
            LyricsAlign.START to R.string.style_align_start,
            LyricsAlign.CENTER to R.string.style_align_center,
            LyricsAlign.END to R.string.style_align_end,
        ).forEach { (align, label) ->
            YumaChip(label = stringResource(label), selected = spec.align == align, onClick = { onChange(spec.copy(align = align)) })
        }
    }
}

@Composable
internal fun ColorsTab(
    spec: LyricsStyleSpec,
    onChange: (LyricsStyleSpec) -> Unit,
) {
    ColorPicker(R.string.style_active_color, spec.activeColor) { onChange(spec.copy(activeColor = it)) }
    ColorPicker(R.string.style_inactive_color, spec.inactiveColor) { onChange(spec.copy(inactiveColor = it)) }
    OptionalSlider(
        titleRes = R.string.style_inactive_alpha,
        value = spec.inactiveAlpha,
        range = 0f..1f,
        defaultWhenEnabled = 0.3f,
        format = { "${(it * 100).roundToInt()}%" },
        onChange = { onChange(spec.copy(inactiveAlpha = it)) },
    )
    ColorPicker(R.string.style_glow_color, spec.glowColor) { onChange(spec.copy(glowColor = it)) }
}

@Composable
internal fun MotionTab(
    spec: LyricsStyleSpec,
    intensity: AnimationIntensity,
    onChange: (LyricsStyleSpec) -> Unit,
) {
    val levelName =
        stringResource(
            when (intensity) {
                AnimationIntensity.OFF -> R.string.animation_intensity_off
                AnimationIntensity.SUBTLE -> R.string.animation_intensity_subtle
                AnimationIntensity.FULL -> R.string.animation_intensity_full
            },
        )
    Text(
        text = stringResource(R.string.style_studio_motion_note, levelName),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = ControlInset, vertical = 12.dp),
    )
    LabeledSlider(R.string.style_glow_strength, spec.glowStrength, 0f..2f, valueText = "${(spec.glowStrength * 100).roundToInt()}%") {
        onChange(spec.copy(glowStrength = it))
    }
    LabeledSlider(R.string.style_animation_speed, spec.animationSpeed, 0.5f..2f, valueText = "×%.2f".format(spec.animationSpeed)) {
        onChange(spec.copy(animationSpeed = it))
    }
    PreferenceGroupTitle(title = stringResource(R.string.style_blur))
    ChipRow {
        listOf(null to R.string.style_use_my_setting, true to R.string.style_blur_on, false to R.string.style_blur_off).forEach { (value, label) ->
            YumaChip(label = stringResource(label), selected = spec.blur == value, onClick = { onChange(spec.copy(blur = value)) })
        }
    }
    if (spec.blur != false) {
        LabeledSlider(R.string.style_blur_strength, spec.blurStrength, 0f..2f, valueText = "${(spec.blurStrength * 100).roundToInt()}%") {
            onChange(spec.copy(blurStrength = it))
        }
    }
}
