/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.ui.screens.settings.customize.studio

import moe.rukamori.archivetune.ui.settings.SettingsDimensions
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import moe.rukamori.archivetune.ui.component.TextFieldDialog
import moe.rukamori.archivetune.ui.component.YumaElasticSlider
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import moe.rukamori.archivetune.ui.component.YumaChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import moe.rukamori.archivetune.R
import moe.rukamori.archivetune.ui.component.PreferenceGroupTitle
import moe.rukamori.archivetune.ui.mods.ModColors
import moe.rukamori.archivetune.ui.theme.yumaClickable

/** Inset shared by every studio control row. */
internal val ControlInset = SettingsDimensions.SpaceXL

internal val SwatchColors =
    listOf(
        "#FFFFFFFF", "#FFFFF4E0", "#FFFFD54F", "#FFFF7A6B", "#FFFF4FA3", "#FFB388FF",
        "#FF64B5F6", "#FF22E4FF", "#FF5CF2B5", "#FFC6FF4D", "#FF9E9E9E", "#FF111111",
    )

@Composable
internal fun ChipRow(content: @Composable () -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = ControlInset, vertical = 4.dp),
    ) { content() }
}

@Composable
internal fun LabeledSlider(
    titleRes: Int,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueText: String,
    onChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = ControlInset, vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(titleRes), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            Text(valueText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        YumaElasticSlider(value = value.coerceIn(range), onValueChange = onChange, valueRange = range)
    }
}

/** A slider that can also be set to "use my setting" (null). */
@Composable
internal fun OptionalSlider(
    titleRes: Int,
    value: Float?,
    range: ClosedFloatingPointRange<Float>,
    defaultWhenEnabled: Float,
    format: (Float) -> String,
    onChange: (Float?) -> Unit,
) {
    PreferenceGroupTitle(title = stringResource(titleRes))
    ChipRow {
        YumaChip(label = stringResource(R.string.style_use_my_setting), selected = value == null, onClick = { onChange(null) })
        YumaChip(label = value?.let(format) ?: format(defaultWhenEnabled), selected = value != null, onClick = { if (value == null) onChange(defaultWhenEnabled) })
    }
    if (value != null) {
        YumaElasticSlider(
            value = value.coerceIn(range),
            onValueChange = onChange,
            valueRange = range,
            modifier = Modifier.padding(horizontal = ControlInset),
        )
    }
}

/** Swatches, "Theme" (null) and a custom hex colour entered in the kit's text dialog. */
@Composable
internal fun ColorPicker(
    titleRes: Int,
    value: String?,
    allowTheme: Boolean = true,
    onChange: (String?) -> Unit,
) {
    var showHexDialog by remember { mutableStateOf(false) }
    PreferenceGroupTitle(title = stringResource(titleRes))
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = ControlInset, vertical = 6.dp),
    ) {
        if (allowTheme) {
            YumaChip(label = stringResource(R.string.style_color_theme), selected = value == null, onClick = { onChange(null) })
        }
        val isCustom = value != null && SwatchColors.none { it.equals(value, ignoreCase = true) }
        YumaChip(
            label = if (isCustom) value.orEmpty() else stringResource(R.string.style_hex_custom),
            selected = isCustom,
            onClick = { showHexDialog = true },
        )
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
    if (showHexDialog) {
        val initial = value?.removePrefix("#").orEmpty()
        TextFieldDialog(
            title = { Text(stringResource(titleRes)) },
            initialTextFieldValue = TextFieldValue(initial, TextRange(initial.length)),
            placeholder = { Text(stringResource(R.string.style_hex_hint)) },
            isInputValid = { ModColors.parse("#" + it.removePrefix("#")) != null },
            onDone = { input -> ModColors.parse("#" + input.removePrefix("#"))?.let { onChange(ModColors.format(it)) } },
            onDismiss = { showHexDialog = false },
        )
    }
    Spacer(Modifier.height(4.dp))
}
