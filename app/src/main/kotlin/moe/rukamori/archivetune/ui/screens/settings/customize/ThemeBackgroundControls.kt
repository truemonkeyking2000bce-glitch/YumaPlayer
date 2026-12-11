/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.ui.screens.settings.customize

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import moe.rukamori.archivetune.home.effects.BackgroundGradientPreset
import moe.rukamori.archivetune.ui.theme.yumaClickable

@Composable
internal fun PresetSwatch(
    label: String,
    selected: Boolean,
    fill: Brush,
    iconRes: Int?,
    onClick: () -> Unit,
) {
    val outline = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier =
            Modifier
                .width(64.dp)
                .semantics {
                    role = Role.RadioButton
                    this.selected = selected
                }
                .yumaClickable(onClick = onClick),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier
                    .size(52.dp)
                    .border(if (selected) 3.dp else 1.dp, outline, CircleShape)
                    .padding(4.dp)
                    .clip(CircleShape)
                    .background(fill),
        ) {
            if (iconRes != null) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

@Composable
internal fun ColorDot(
    color: Color,
    selected: Boolean,
    onClick: (Color) -> Unit,
) {
    val outline = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    Box(
        modifier =
            Modifier
                .size(48.dp)
                .semantics {
                    role = Role.RadioButton
                    this.selected = selected
                }
                .yumaClickable(onClick = { onClick(color) })
                .border(if (selected) 3.dp else 1.dp, outline, CircleShape)
                .padding(4.dp)
                .clip(CircleShape)
                .background(color),
    )
}

@Composable
internal fun GradientCard(
    preset: BackgroundGradientPreset,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val outline = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    val label = stringResource(preset.labelRes)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier =
            Modifier
                .semantics {
                    role = Role.RadioButton
                    this.selected = selected
                    contentDescription = label
                }
                .yumaClickable(onClick = onClick),
    ) {
        Box(
            modifier =
                Modifier
                    .size(width = 72.dp, height = 96.dp)
                    .border(if (selected) 3.dp else 1.dp, outline, RoundedCornerShape(18.dp))
                    .padding(4.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.verticalGradient(preset.colors)),
        )
        Spacer(Modifier.height(6.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall)
    }
}
