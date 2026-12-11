/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.ui.screens.settings.customize.studio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import moe.rukamori.archivetune.R
import moe.rukamori.archivetune.mods.pack.BuiltInModStyles
import moe.rukamori.archivetune.ui.component.PreferenceGroupTitle
import moe.rukamori.archivetune.ui.mods.ModColors
import moe.rukamori.archivetune.ui.mods.ModStyle
import moe.rukamori.archivetune.ui.theme.yumaClickable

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
            modifier = Modifier.padding(horizontal = ControlInset, vertical = 8.dp),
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
    val colorScheme = MaterialTheme.colorScheme
    val bg = style.lyrics.background
    val colors = bg.colors.mapNotNull(ModColors::parse)
    val fill =
        when {
            colors.size >= 2 -> Brush.verticalGradient(colors)
            colors.size == 1 -> Brush.verticalGradient(listOf(colors[0], colors[0]))
            else -> Brush.verticalGradient(listOf(colorScheme.surfaceContainerHigh, colorScheme.surfaceContainerHighest))
        }
    val text = ModColors.parse(style.lyrics.activeColor) ?: colorScheme.onSurface
    val glow = ModColors.parse(style.lyrics.glowColor) ?: text
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(fill),
    ) {
        Box(Modifier.size(16.dp).clip(CircleShape).background(glow.copy(alpha = 0.55f)))
        Box(Modifier.size(8.dp).clip(CircleShape).background(text))
    }
}
