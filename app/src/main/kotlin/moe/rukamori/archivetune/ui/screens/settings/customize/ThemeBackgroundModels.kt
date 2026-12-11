/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.ui.screens.settings.customize

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.selected
import moe.rukamori.archivetune.R
import moe.rukamori.archivetune.constants.HomeBackgroundStyle
import moe.rukamori.archivetune.ui.screens.settings.DarkMode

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
