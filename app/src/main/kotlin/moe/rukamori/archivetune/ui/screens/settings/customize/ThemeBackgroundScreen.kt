/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.ui.screens.settings.customize

import moe.rukamori.archivetune.ui.screens.settings.customize.studio.ChipRow
import moe.rukamori.archivetune.ui.component.YumaChip
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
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
import moe.rukamori.archivetune.ui.component.PreferenceGroupTitle
import moe.rukamori.archivetune.ui.screens.settings.DarkMode
import moe.rukamori.archivetune.ui.screens.settings.components.YumaSettingsScaffold
import moe.rukamori.archivetune.ui.screens.settings.graphics.GraphicsContract
import moe.rukamori.archivetune.utils.PreferenceStore
import moe.rukamori.archivetune.ui.utils.backToMain
import moe.rukamori.archivetune.utils.dataStore
import moe.rukamori.archivetune.utils.rememberEnumPreference
import moe.rukamori.archivetune.utils.rememberPreference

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
                YumaChip(
                    label = stringResource(option.labelRes),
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
                YumaChip(
                    label = stringResource(option.labelRes),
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
                )
            }
        }

        BackgroundKindOptions(
            kind = kind,
            solidColor = solidColor,
            onSolidColorChange = { solidColor = it },
            gradientPreset = gradientPreset,
            onGradientPresetChange = { gradientPreset = it },
            imageUri = imageUri,
            imageDim = imageDim,
            onImageDimChange = { imageDim = it },
            onPickImage = { imagePicker.launch(arrayOf("image/*")) },
            onOpenAnimatedStyles = { navController.navigate(GraphicsContract.GRAPHICS_SETTINGS_ROUTE) },
        )

        Spacer(Modifier.height(24.dp))
    }
}
