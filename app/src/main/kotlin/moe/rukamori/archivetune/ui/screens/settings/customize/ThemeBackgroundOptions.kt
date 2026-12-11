/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.ui.screens.settings.customize

import moe.rukamori.archivetune.ui.component.YumaElasticSlider
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import moe.rukamori.archivetune.R
import moe.rukamori.archivetune.home.effects.BackgroundGradientPreset
import moe.rukamori.archivetune.home.effects.SolidBackgroundSwatches
import moe.rukamori.archivetune.ui.component.PreferenceEntry
import moe.rukamori.archivetune.ui.component.PreferenceGroup

/** The options shown under the chosen background type. */
@Composable
internal fun BackgroundKindOptions(
    kind: BackgroundKind,
    solidColor: Int,
    onSolidColorChange: (Int) -> Unit,
    gradientPreset: BackgroundGradientPreset,
    onGradientPresetChange: (BackgroundGradientPreset) -> Unit,
    imageUri: String,
    imageDim: Float,
    onImageDimChange: (Float) -> Unit,
    onPickImage: () -> Unit,
    onOpenAnimatedStyles: () -> Unit,
) {
    when (kind) {
        BackgroundKind.NONE -> Unit

        BackgroundKind.ANIMATED -> {
            PreferenceGroup {
                item {
                    PreferenceEntry(
                        title = { Text(stringResource(R.string.background_more_animated)) },
                        icon = { Icon(painterResource(R.drawable.animation), null, modifier = Modifier.size(24.dp)) },
                        onClick = onOpenAnimatedStyles,
                        showChevron = true,
                    )
                }
            }
        }

        BackgroundKind.SOLID -> {
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 8.dp),
            ) {
                SolidBackgroundSwatches.forEach { argb ->
                    val color = Color(argb)
                    ColorDot(
                        color = color,
                        selected = argb == solidColor,
                        onClick = { onSolidColorChange(argb) },
                    )
                }
                ColorDot(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    selected = solidColor == MaterialTheme.colorScheme.primaryContainer.toArgb(),
                    onClick = { onSolidColorChange(it.toArgb()) },
                )
            }
        }

        BackgroundKind.GRADIENT -> {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 8.dp),
            ) {
                BackgroundGradientPreset.entries.forEach { preset ->
                    GradientCard(
                        preset = preset,
                        selected = preset == gradientPreset,
                        onClick = { onGradientPresetChange(preset) },
                    )
                }
            }
        }

        BackgroundKind.IMAGE -> {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)) {
                if (imageUri.isNotBlank()) {
                    AsyncImage(
                        model = imageUri,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(20.dp)),
                    )
                    Spacer(Modifier.height(12.dp))
                }
                FilledTonalButton(onClick = onPickImage) {
                    Icon(painterResource(R.drawable.image), null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(
                            if (imageUri.isBlank()) R.string.background_pick_image else R.string.background_change_image,
                        ),
                    )
                }
                if (imageUri.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.background_image_dim),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    YumaElasticSlider(
                        value = imageDim,
                        onValueChange = onImageDimChange,
                        valueRange = 0f..0.85f,
                    )
                }
            }
        }
    }
}
