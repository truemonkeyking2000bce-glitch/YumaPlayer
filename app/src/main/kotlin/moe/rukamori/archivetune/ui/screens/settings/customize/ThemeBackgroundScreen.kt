/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.ui.screens.settings.customize

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import moe.rukamori.archivetune.R
import moe.rukamori.archivetune.constants.CustomThemeColorKey
import moe.rukamori.archivetune.constants.DarkModeKey
import moe.rukamori.archivetune.constants.DynamicThemeKey
import moe.rukamori.archivetune.constants.HomeBackgroundGradientPresetKey
import moe.rukamori.archivetune.constants.HomeBackgroundImageDimKey
import moe.rukamori.archivetune.constants.HomeBackgroundImageUriKey
import moe.rukamori.archivetune.constants.HomeBackgroundSolidColorKey
import moe.rukamori.archivetune.constants.HomeBackgroundStyle
import moe.rukamori.archivetune.constants.HomeBackgroundStyleKey
import moe.rukamori.archivetune.constants.PureBlackKey
import moe.rukamori.archivetune.constants.RandomHomeBackgroundOnStartupKey
import moe.rukamori.archivetune.constants.RandomThemeOnStartupKey
import moe.rukamori.archivetune.home.effects.BackgroundGradientPreset
import moe.rukamori.archivetune.home.effects.DEFAULT_IMAGE_DIM
import moe.rukamori.archivetune.home.effects.DEFAULT_SOLID_BACKGROUND
import moe.rukamori.archivetune.home.effects.SolidBackgroundSwatches
import moe.rukamori.archivetune.ui.component.PreferenceEntry
import moe.rukamori.archivetune.ui.component.PreferenceGroup
import moe.rukamori.archivetune.ui.component.PreferenceGroupTitle
import moe.rukamori.archivetune.ui.screens.settings.DarkMode
import moe.rukamori.archivetune.ui.screens.settings.components.YumaSettingsScaffold
import moe.rukamori.archivetune.ui.screens.settings.graphics.GraphicsContract
import moe.rukamori.archivetune.ui.theme.yumaClickable
import moe.rukamori.archivetune.utils.PreferenceStore
import moe.rukamori.archivetune.ui.utils.backToMain
import moe.rukamori.archivetune.utils.dataStore
import moe.rukamori.archivetune.utils.rememberEnumPreference
import moe.rukamori.archivetune.utils.rememberPreference

/** A one-tap accent preset. [hex] null with [dynamic] false means "System" (Material You). */
@Immutable
internal data class ThemePreset(
    @StringRes val labelRes: Int,
    val swatch: Color?,
    val dynamic: Boolean = false,
    val hex: String? = swatch?.let { String.format("#%06X", 0xFFFFFF and it.toArgb()) },
) {
    fun storedColorValue(): String = hex ?: "default"

    companion object {
        val All =
            listOf(
                ThemePreset(R.string.theme_preset_album_art, swatch = null, dynamic = true),
                ThemePreset(R.string.theme_preset_system, swatch = null),
                ThemePreset(R.string.theme_preset_rose, Color(0xFFED5564)),
                ThemePreset(R.string.theme_preset_ocean, Color(0xFF2F80ED)),
                ThemePreset(R.string.theme_preset_forest, Color(0xFF2E9E6A)),
                ThemePreset(R.string.theme_preset_sunset, Color(0xFFF2994A)),
                ThemePreset(R.string.theme_preset_lavender, Color(0xFF9B7BEA)),
                ThemePreset(R.string.theme_preset_graphite, Color(0xFF6B7280)),
            )

        fun selected(
            dynamicTheme: Boolean,
            customThemeColor: String,
        ): ThemePreset? =
            when {
                dynamicTheme -> All.first { it.dynamic }
                customThemeColor == "default" -> All.first { !it.dynamic && it.hex == null }
                else -> All.firstOrNull { it.hex.equals(customThemeColor, ignoreCase = true) }
            }
    }
}

internal enum class ThemeModeOption(
    @StringRes val labelRes: Int,
) {
    LIGHT(R.string.theme_mode_light),
    DARK(R.string.theme_mode_dark),
    SYSTEM(R.string.theme_mode_system),
    AMOLED(R.string.theme_mode_amoled),
    ;

    companion object {
        fun from(darkMode: DarkMode, pureBlack: Boolean): ThemeModeOption =
            when (darkMode) {
                DarkMode.OFF -> LIGHT
                DarkMode.AUTO -> SYSTEM
                DarkMode.ON -> if (pureBlack) AMOLED else DARK
            }
    }
}

internal enum class BackgroundKind(
    @StringRes val labelRes: Int,
) {
    NONE(R.string.background_none),
    ANIMATED(R.string.background_animated),
    SOLID(R.string.background_solid),
    GRADIENT(R.string.background_gradient),
    IMAGE(R.string.background_image),
    ;

    companion object {
        fun from(style: HomeBackgroundStyle): BackgroundKind =
            when (style) {
                HomeBackgroundStyle.OFF -> NONE
                HomeBackgroundStyle.SOLID -> SOLID
                HomeBackgroundStyle.GRADIENT -> GRADIENT
                HomeBackgroundStyle.IMAGE -> IMAGE
                else -> ANIMATED
            }
    }
}

/**
 * One place for theme color, light/dark mode and the app background. Writes only the preferences the
 * theme and background pipeline already read; the full palette picker and animated styles stay one tap away.
 */
@Composable
fun ThemeBackgroundScreen(navController: NavController) {
    val context = LocalContext.current
    val dynamicTheme by rememberPreference(DynamicThemeKey, defaultValue = true)
    val customThemeColor by rememberPreference(CustomThemeColorKey, defaultValue = "default")
    val darkMode by rememberEnumPreference(DarkModeKey, DarkMode.AUTO)
    val pureBlack by rememberPreference(PureBlackKey, defaultValue = false)
    var backgroundStyle by rememberEnumPreference(HomeBackgroundStyleKey, HomeBackgroundStyle.TONAL)
    var solidColor by rememberPreference(HomeBackgroundSolidColorKey, DEFAULT_SOLID_BACKGROUND)
    var gradientPreset by rememberEnumPreference(HomeBackgroundGradientPresetKey, BackgroundGradientPreset.DUSK)
    var imageUri by rememberPreference(HomeBackgroundImageUriKey, "")
    var imageDim by rememberPreference(HomeBackgroundImageDimKey, DEFAULT_IMAGE_DIM)

    fun applyBackground(style: HomeBackgroundStyle) {
        PreferenceStore.launchEdit(context.dataStore) {
            this[HomeBackgroundStyleKey] = style.name
            // A deliberately chosen background must not be replaced by a random one at next launch.
            this[RandomHomeBackgroundOnStartupKey] = false
        }
    }

    val imagePicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri != null) {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val previous = imageUri
                if (previous.isNotBlank() && previous != uri.toString()) {
                    runCatching {
                        context.contentResolver.releasePersistableUriPermission(
                            Uri.parse(previous),
                            Intent.FLAG_GRANT_READ_URI_PERMISSION,
                        )
                    }
                }
                imageUri = uri.toString()
                applyBackground(HomeBackgroundStyle.IMAGE)
            }
        }

    YumaSettingsScaffold(
        title = { Text(stringResource(R.string.settings_theme_background)) },
        onBackClick = navController::navigateUp,
        onBackLongClick = navController::backToMain,
    ) {
        // ---- Mode ----
        PreferenceGroupTitle(title = stringResource(R.string.theme_mode))
        ChipRow {
            val selectedMode = ThemeModeOption.from(darkMode, pureBlack)
            ThemeModeOption.entries.forEach { option ->
                FilterChip(
                    selected = option == selectedMode,
                    onClick = {
                        PreferenceStore.launchEdit(context.dataStore) {
                            when (option) {
                                ThemeModeOption.LIGHT -> this[DarkModeKey] = DarkMode.OFF.name
                                ThemeModeOption.SYSTEM -> this[DarkModeKey] = DarkMode.AUTO.name
                                ThemeModeOption.DARK -> {
                                    this[DarkModeKey] = DarkMode.ON.name
                                    this[PureBlackKey] = false
                                }
                                ThemeModeOption.AMOLED -> {
                                    this[DarkModeKey] = DarkMode.ON.name
                                    this[PureBlackKey] = true
                                }
                            }
                        }
                    },
                    label = { Text(stringResource(option.labelRes)) },
                )
            }
        }

        // ---- Color presets ----
        PreferenceGroupTitle(title = stringResource(R.string.theme_presets))
        val selectedPreset = ThemePreset.selected(dynamicTheme, customThemeColor)
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 8.dp),
        ) {
            ThemePreset.All.forEach { preset ->
                PresetSwatch(
                    label = stringResource(preset.labelRes),
                    selected = preset == selectedPreset,
                    fill =
                        preset.swatch?.let { Brush.linearGradient(listOf(it, it.copy(alpha = 0.7f))) }
                            ?: Brush.sweepGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.tertiary,
                                    MaterialTheme.colorScheme.secondary,
                                    MaterialTheme.colorScheme.primary,
                                ),
                            ),
                    iconRes = if (preset.dynamic) R.drawable.image else null,
                    onClick = {
                        PreferenceStore.launchEdit(context.dataStore) {
                            this[DynamicThemeKey] = preset.dynamic
                            if (!preset.dynamic) this[CustomThemeColorKey] = preset.storedColorValue()
                            this[RandomThemeOnStartupKey] = false
                        }
                    },
                )
            }
            PresetSwatch(
                label = stringResource(R.string.theme_preset_custom),
                selected = selectedPreset == null,
                fill = Brush.linearGradient(listOf(MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.surfaceContainerHighest)),
                iconRes = R.drawable.ic_palette,
                onClick = {
                    PreferenceStore.launchEdit(context.dataStore) { this[DynamicThemeKey] = false }
                    navController.navigate("settings/appearance/palette_picker")
                },
            )
        }

        // ---- Background ----
        PreferenceGroupTitle(title = stringResource(R.string.background_type))
        val kind = BackgroundKind.from(backgroundStyle)
        ChipRow {
            BackgroundKind.entries.forEach { option ->
                FilterChip(
                    selected = option == kind,
                    onClick = {
                        when (option) {
                            BackgroundKind.NONE -> applyBackground(HomeBackgroundStyle.OFF)
                            BackgroundKind.ANIMATED ->
                                if (kind != BackgroundKind.ANIMATED) applyBackground(HomeBackgroundStyle.TONAL)
                            BackgroundKind.SOLID -> applyBackground(HomeBackgroundStyle.SOLID)
                            BackgroundKind.GRADIENT -> applyBackground(HomeBackgroundStyle.GRADIENT)
                            BackgroundKind.IMAGE ->
                                if (imageUri.isBlank()) imagePicker.launch(arrayOf("image/*")) else applyBackground(HomeBackgroundStyle.IMAGE)
                        }
                    },
                    label = { Text(stringResource(option.labelRes)) },
                )
            }
        }

        when (kind) {
            BackgroundKind.NONE -> Unit

            BackgroundKind.ANIMATED -> {
                PreferenceGroup {
                    item {
                        PreferenceEntry(
                            title = { Text(stringResource(R.string.background_more_animated)) },
                            icon = { Icon(painterResource(R.drawable.animation), null, modifier = Modifier.size(24.dp)) },
                            onClick = { navController.navigate(GraphicsContract.GRAPHICS_SETTINGS_ROUTE) },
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
                            onClick = { solidColor = argb },
                        )
                    }
                    ColorDot(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        selected = solidColor == MaterialTheme.colorScheme.primaryContainer.toArgb(),
                        onClick = { solidColor = it.toArgb() },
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
                            onClick = { gradientPreset = preset },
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
                    FilledTonalButton(onClick = { imagePicker.launch(arrayOf("image/*")) }) {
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
                        Slider(
                            value = imageDim,
                            onValueChange = { imageDim = it },
                            valueRange = 0f..0.85f,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier =
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 4.dp),
    ) {
        content()
    }
}

@Composable
private fun PresetSwatch(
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
private fun ColorDot(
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
private fun GradientCard(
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
