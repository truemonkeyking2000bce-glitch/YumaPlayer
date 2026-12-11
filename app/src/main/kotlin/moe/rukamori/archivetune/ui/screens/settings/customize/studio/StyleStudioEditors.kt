/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.ui.screens.settings.customize.studio

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import moe.rukamori.archivetune.R
import moe.rukamori.archivetune.constants.AnimationIntensity
import moe.rukamori.archivetune.constants.SliderStyle
import moe.rukamori.archivetune.home.effects.BackgroundGradientPreset
import moe.rukamori.archivetune.mods.ModImage
import moe.rukamori.archivetune.mods.pack.BuiltInModStyles
import moe.rukamori.archivetune.ui.component.PreferenceGroupTitle
import moe.rukamori.archivetune.ui.component.lyrics.YumaLyricsDocument
import moe.rukamori.archivetune.ui.component.lyrics.YumaLyricsLine
import moe.rukamori.archivetune.ui.component.lyrics.YumaLyricsWord
import moe.rukamori.archivetune.ui.mods.BackgroundSpec
import moe.rukamori.archivetune.ui.mods.BackgroundType
import moe.rukamori.archivetune.ui.mods.FontSource
import moe.rukamori.archivetune.ui.mods.FontSpec
import moe.rukamori.archivetune.ui.mods.LyricsAlign
import moe.rukamori.archivetune.ui.mods.LyricsPresentation
import moe.rukamori.archivetune.ui.mods.LyricsStyleSpec
import moe.rukamori.archivetune.ui.mods.ModColors
import moe.rukamori.archivetune.ui.mods.ModStyle
import moe.rukamori.archivetune.ui.mods.PlaybarStyleSpec
import moe.rukamori.archivetune.ui.theme.yumaClickable
import kotlin.math.roundToInt

/** An original, word-timed demo verse used only by the preview. */
internal object DemoLyrics {
    private val verse =
        listOf(
            "City lights are humming low",
            "Every street a silver glow",
            "Hold the beat and let it go",
            "We were never moving slow",
            "Sing it back and say hello",
            "Till the morning starts to show",
        )
    private const val LINE_MS = 3_200L
    private const val GAP_MS = 250L
    const val LOOP_MS: Long = (LINE_MS + GAP_MS) * 6 + 1_000L

    val document: YumaLyricsDocument =
        YumaLyricsDocument(
            lines =
                verse.mapIndexed { index, text ->
                    val start = 600L + index * (LINE_MS + GAP_MS)
                    val words = text.split(' ')
                    val step = LINE_MS / words.size
                    YumaLyricsLine(
                        timeMs = start,
                        endTimeMs = start + LINE_MS,
                        text = text,
                        words =
                            words.mapIndexed { w, word ->
                                YumaLyricsWord(
                                    text = if (w < words.lastIndex) "$word " else word,
                                    startMs = start + w * step,
                                    endMs = start + (w + 1) * step,
                                )
                            },
                    )
                },
            isWordSynced = true,
        )
}

private val SwatchColors =
    listOf(
        "#FFFFFFFF", "#FFFFF4E0", "#FFFFD54F", "#FFFF7A6B", "#FFFF4FA3", "#FFB388FF",
        "#FF64B5F6", "#FF22E4FF", "#FF5CF2B5", "#FFC6FF4D", "#FF9E9E9E", "#FF111111",
    )

// ---------------------------------------------------------------- Presets

@Composable
internal fun PresetsTab(
    draft: ModStyle,
    presets: List<ModStyle>,
    onPick: (ModStyle) -> Unit,
    onDelete: (ModStyle) -> Unit,
) {
    PreferenceGroupTitle(title = stringResource(R.string.style_builtin_presets))
    PresetRow(BuiltInModStyles.All, selectedName = draft.name, onPick = onPick, onDelete = null)
    PreferenceGroupTitle(title = stringResource(R.string.style_my_presets))
    if (presets.isEmpty()) {
        Text(
            text = stringResource(R.string.style_no_presets),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        )
    } else {
        PresetRow(presets, selectedName = draft.name, onPick = onPick, onDelete = onDelete)
    }
}

@Composable
private fun PresetRow(
    styles: List<ModStyle>,
    selectedName: String,
    onPick: (ModStyle) -> Unit,
    onDelete: ((ModStyle) -> Unit)?,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        styles.forEach { style ->
            val selected = style.name == selectedName
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
                        .semantics {
                            role = Role.RadioButton
                            this.selected = selected
                        }
                        .yumaClickable(onClick = { onPick(style) })
                        .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                PresetSwatch(style)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(style.name.ifBlank { "Custom" }, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        stringResource(style.lyrics.presentation.labelRes()),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (onDelete != null) {
                    IconButton(onClick = { onDelete(style) }) {
                        Icon(painterResource(R.drawable.delete), contentDescription = stringResource(R.string.style_studio_delete))
                    }
                }
            }
        }
    }
}

@Composable
private fun PresetSwatch(style: ModStyle) {
    val bg = style.lyrics.background
    val colors = bg.colors.mapNotNull(ModColors::parse)
    val fill =
        when {
            colors.size >= 2 -> Brush.verticalGradient(colors)
            colors.size == 1 -> Brush.verticalGradient(listOf(colors[0], colors[0]))
            else -> Brush.verticalGradient(listOf(Color(0xFF1B1E26), Color(0xFF2A2F3B)))
        }
    val text = ModColors.parse(style.lyrics.activeColor) ?: Color.White
    val glow = ModColors.parse(style.lyrics.glowColor) ?: text
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(fill),
    ) {
        Box(Modifier.size(16.dp).clip(CircleShape).background(glow.copy(alpha = 0.55f)))
        Box(Modifier.size(8.dp).clip(CircleShape).background(text))
    }
}

// ---------------------------------------------------------------- Lyrics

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
            FilterChip(
                selected = spec.font.source == source,
                onClick = { onChange(spec.copy(font = FontSpec(source))) },
                label = { Text(stringResource(label)) },
            )
        }
        FilterChip(
            selected = spec.font.source == FontSource.ASSET,
            onClick = onPickFont,
            label = { Text(stringResource(R.string.style_font_custom)) },
        )
    }

    LabeledSlider(R.string.style_size, spec.sizeScale, 0.6f..1.6f, valueText = "×%.2f".format(spec.sizeScale)) {
        onChange(spec.copy(sizeScale = it))
    }
    LabeledSlider(R.string.style_weight, spec.weight.toFloat(), 300f..900f, steps = 5, valueText = spec.weight.toString()) {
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
            FilterChip(selected = spec.align == align, onClick = { onChange(spec.copy(align = align)) }, label = { Text(stringResource(label)) })
        }
    }
}

// ---------------------------------------------------------------- Colors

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

// ---------------------------------------------------------------- Motion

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
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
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
            FilterChip(selected = spec.blur == value, onClick = { onChange(spec.copy(blur = value)) }, label = { Text(stringResource(label)) })
        }
    }
    if (spec.blur != false) {
        LabeledSlider(R.string.style_blur_strength, spec.blurStrength, 0f..2f, valueText = "${(spec.blurStrength * 100).roundToInt()}%") {
            onChange(spec.copy(blurStrength = it))
        }
    }
}

// ---------------------------------------------------------------- Background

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
            FilterChip(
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
                label = { Text(stringResource(label)) },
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
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 8.dp),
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
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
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

// ---------------------------------------------------------------- Playbar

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
        FilterChip(selected = spec.sliderStyle == null, onClick = { onChange(spec.copy(sliderStyle = null)) }, label = { Text(stringResource(R.string.style_use_my_setting)) })
        SliderStyle.entries.forEach { style ->
            FilterChip(selected = spec.sliderStyle == style.name, onClick = { onChange(spec.copy(sliderStyle = style.name)) }, label = { Text(style.name) })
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
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp),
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

// ---------------------------------------------------------------- Shared controls

@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 4.dp),
    ) { content() }
}

@Composable
private fun LabeledSlider(
    titleRes: Int,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueText: String,
    steps: Int = 0,
    onChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(titleRes), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            Text(valueText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(value = value.coerceIn(range), onValueChange = onChange, valueRange = range, steps = steps)
    }
}

/** A slider that can also be set to "use my setting" (null). */
@Composable
private fun OptionalSlider(
    titleRes: Int,
    value: Float?,
    range: ClosedFloatingPointRange<Float>,
    defaultWhenEnabled: Float,
    format: (Float) -> String,
    onChange: (Float?) -> Unit,
) {
    PreferenceGroupTitle(title = stringResource(titleRes))
    ChipRow {
        FilterChip(selected = value == null, onClick = { onChange(null) }, label = { Text(stringResource(R.string.style_use_my_setting)) })
        FilterChip(selected = value != null, onClick = { if (value == null) onChange(defaultWhenEnabled) }, label = { Text(value?.let(format) ?: format(defaultWhenEnabled)) })
    }
    if (value != null) {
        Slider(
            value = value.coerceIn(range),
            onValueChange = onChange,
            valueRange = range,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
    }
}

/** Swatches (plus "Theme" = null) and a hex field. */
@Composable
private fun ColorPicker(
    titleRes: Int,
    value: String?,
    allowTheme: Boolean = true,
    onChange: (String?) -> Unit,
) {
    PreferenceGroupTitle(title = stringResource(titleRes))
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 6.dp),
    ) {
        if (allowTheme) {
            FilterChip(selected = value == null, onClick = { onChange(null) }, label = { Text(stringResource(R.string.style_color_theme)) })
        }
        SwatchColors.forEach { hex ->
            val color = ModColors.parse(hex) ?: return@forEach
            val selected = value.equals(hex, ignoreCase = true)
            Box(
                modifier =
                    Modifier
                        .size(36.dp)
                        .border(if (selected) 3.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, CircleShape)
                        .padding(3.dp)
                        .clip(CircleShape)
                        .background(color)
                        .semantics {
                            role = Role.RadioButton
                            this.selected = selected
                            contentDescription = hex
                        }.yumaClickable(onClick = { onChange(hex) }),
            )
        }
    }
    var hexText by remember(value) { mutableStateOf(value?.removePrefix("#").orEmpty()) }
    OutlinedTextField(
        value = hexText,
        onValueChange = { input ->
            hexText = input.filter { it.isLetterOrDigit() }.take(8)
            ModColors.parse("#$hexText")?.let { onChange(ModColors.format(it)) }
        },
        singleLine = true,
        prefix = { Text("#") },
        placeholder = { Text(stringResource(R.string.style_hex_hint).removePrefix("#")) },
        modifier = Modifier.padding(horizontal = 24.dp).width(180.dp),
    )
    Spacer(Modifier.height(4.dp))
}
