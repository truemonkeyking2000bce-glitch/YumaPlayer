/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.ui.screens.settings.customize

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import moe.rukamori.archivetune.LocalAnimationIntensity
import moe.rukamori.archivetune.R
import moe.rukamori.archivetune.constants.AnimationIntensity
import moe.rukamori.archivetune.constants.AnimationLevelKey
import moe.rukamori.archivetune.constants.DisableAnimationsKey
import moe.rukamori.archivetune.constants.RecommendationBubbleMode
import moe.rukamori.archivetune.constants.RecommendationBubbleModeKey
import moe.rukamori.archivetune.constants.ServiceSwitcherEnabledKey
import moe.rukamori.archivetune.ui.component.EnumListPreference
import moe.rukamori.archivetune.ui.component.PreferenceEntry
import moe.rukamori.archivetune.ui.component.PreferenceGroup
import moe.rukamori.archivetune.ui.component.SwitchPreference
import moe.rukamori.archivetune.ui.motion.rememberSystemAnimationsEnabled
import moe.rukamori.archivetune.utils.PreferenceStore
import moe.rukamori.archivetune.utils.dataStore
import moe.rukamori.archivetune.utils.rememberEnumPreference
import moe.rukamori.archivetune.utils.rememberPreference

object CustomizeRoutes {
    const val THEME_BACKGROUND = "settings/appearance/theme_background"
    const val HOME_LAYOUT = "settings/appearance/home_layout"
    const val STYLE_STUDIO = "settings/appearance/style_studio"
    const val MODS = "settings/appearance/mods"
}

/**
 * Theme, background, motion and Home layout controls, grouped at the top of Appearance so they are one
 * tap away. Each control writes the same preferences the rest of the app already reads.
 */
@Composable
internal fun AppearanceCustomizeSection(
    onNavigateThemeBackground: () -> Unit,
    onNavigateHomeLayout: () -> Unit,
    modifier: Modifier = Modifier,
    onNavigateStyleStudio: () -> Unit = {},
    onNavigateMods: () -> Unit = {},
) {
    val context = LocalContext.current
    val currentIntensity = LocalAnimationIntensity.current
    val systemAnimationsEnabled = rememberSystemAnimationsEnabled()
    var bubbleMode by rememberEnumPreference(RecommendationBubbleModeKey, RecommendationBubbleMode.FLOATING)
    var serviceSwitcherEnabled by rememberPreference(ServiceSwitcherEnabledKey, defaultValue = true)

    PreferenceGroup(
        title = stringResource(R.string.settings_motion_title),
        modifier = modifier,
    ) {
        item {
            PreferenceEntry(
                title = { Text(stringResource(R.string.settings_theme_background)) },
                description = stringResource(R.string.settings_theme_background_desc),
                icon = { Icon(painterResource(R.drawable.ic_palette), null, modifier = Modifier.size(24.dp)) },
                onClick = onNavigateThemeBackground,
                showChevron = true,
            )
        }

        item {
            PreferenceEntry(
                title = { Text(stringResource(R.string.style_studio_title)) },
                description = stringResource(R.string.style_studio_desc),
                icon = { Icon(painterResource(R.drawable.lyrics), null, modifier = Modifier.size(24.dp)) },
                onClick = onNavigateStyleStudio,
                showChevron = true,
            )
        }

        item {
            PreferenceEntry(
                title = { Text(stringResource(R.string.mods_title)) },
                description = stringResource(R.string.mods_desc),
                icon = { Icon(painterResource(R.drawable.auto_awesome), null, modifier = Modifier.size(24.dp)) },
                onClick = onNavigateMods,
                showChevron = true,
            )
        }

        item {
            EnumListPreference(
                title = { Text(stringResource(R.string.settings_animation_intensity)) },
                description =
                    if (systemAnimationsEnabled) {
                        stringResource(R.string.settings_animation_intensity_desc)
                    } else {
                        stringResource(R.string.animation_intensity_system_off)
                    },
                icon = { Icon(painterResource(R.drawable.animation), null, modifier = Modifier.size(24.dp)) },
                selectedValue = currentIntensity,
                valueText = { intensity ->
                    when (intensity) {
                        AnimationIntensity.OFF -> stringResource(R.string.animation_intensity_off)
                        AnimationIntensity.SUBTLE -> stringResource(R.string.animation_intensity_subtle)
                        AnimationIntensity.FULL -> stringResource(R.string.animation_intensity_full)
                    }
                },
                onValueSelected = { intensity ->
                    // "Off" stays on the existing toggle so the Graphics screen and this selector agree.
                    PreferenceStore.launchEdit(context.dataStore) {
                        this[DisableAnimationsKey] = intensity == AnimationIntensity.OFF
                        if (intensity != AnimationIntensity.OFF) this[AnimationLevelKey] = intensity.name
                    }
                },
                isEnabled = systemAnimationsEnabled,
            )
        }
    }

    PreferenceGroup(title = stringResource(R.string.settings_home_customization)) {
        item {
            PreferenceEntry(
                title = { Text(stringResource(R.string.settings_edit_home_layout)) },
                description = stringResource(R.string.settings_edit_home_layout_desc),
                icon = { Icon(painterResource(R.drawable.drag_handle), null, modifier = Modifier.size(24.dp)) },
                onClick = onNavigateHomeLayout,
                showChevron = true,
            )
        }

        item {
            EnumListPreference(
                title = { Text(stringResource(R.string.settings_recommendation_bubble)) },
                icon = { Icon(painterResource(R.drawable.auto_awesome), null, modifier = Modifier.size(24.dp)) },
                selectedValue = bubbleMode,
                valueText = { mode ->
                    when (mode) {
                        RecommendationBubbleMode.FLOATING -> stringResource(R.string.recommendation_bubble_floating)
                        RecommendationBubbleMode.INLINE -> stringResource(R.string.recommendation_bubble_inline)
                        RecommendationBubbleMode.OFF -> stringResource(R.string.recommendation_bubble_off)
                    }
                },
                onValueSelected = { bubbleMode = it },
            )
        }

        item {
            SwitchPreference(
                title = { Text(stringResource(R.string.settings_service_switcher)) },
                description = stringResource(R.string.settings_service_switcher_desc),
                icon = { Icon(painterResource(R.drawable.library_music), null, modifier = Modifier.size(24.dp)) },
                checked = serviceSwitcherEnabled,
                onCheckedChange = { serviceSwitcherEnabled = it },
            )
        }
    }
}
