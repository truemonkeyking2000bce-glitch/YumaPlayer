/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.home.effects

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import moe.rukamori.archivetune.R
import moe.rukamori.archivetune.constants.HomeBackgroundGradientPresetKey
import moe.rukamori.archivetune.constants.HomeBackgroundImageDimKey
import moe.rukamori.archivetune.constants.HomeBackgroundImageUriKey
import moe.rukamori.archivetune.constants.HomeBackgroundSolidColorKey
import moe.rukamori.archivetune.constants.HomeBackgroundStyle
import moe.rukamori.archivetune.utils.rememberEnumPreference
import moe.rukamori.archivetune.utils.rememberPreference

/** Two/three-stop gradients offered for the GRADIENT background. Names are persisted. */
enum class BackgroundGradientPreset(
    @StringRes val labelRes: Int,
    val colors: List<Color>,
) {
    DUSK(R.string.background_gradient_dusk, listOf(Color(0xFF2B1B4D), Color(0xFF8E3B6C), Color(0xFFE07A5F))),
    AURORA(R.string.background_gradient_aurora, listOf(Color(0xFF0B2A3C), Color(0xFF1F7A6E), Color(0xFF7BD389))),
    EMBER(R.string.background_gradient_ember, listOf(Color(0xFF2A0E0E), Color(0xFF8C2F1B), Color(0xFFF2A541))),
    LAGOON(R.string.background_gradient_lagoon, listOf(Color(0xFF06283D), Color(0xFF1363DF), Color(0xFF47B5FF))),
    MIDNIGHT(R.string.background_gradient_midnight, listOf(Color(0xFF05060A), Color(0xFF1B1F3B), Color(0xFF3A3F72))),
    BLOOM(R.string.background_gradient_bloom, listOf(Color(0xFFFFD6E0), Color(0xFFE9C6FF), Color(0xFFB8E1FF))),
    ;

    fun brush(): Brush = Brush.verticalGradient(colors)
}

/** Default colors offered for the SOLID background (ARGB). */
val SolidBackgroundSwatches: List<Int> =
    listOf(
        0xFF101014.toInt(),
        0xFF1C2333.toInt(),
        0xFF20302A.toInt(),
        0xFF3A1F2B.toInt(),
        0xFF2E2440.toInt(),
        0xFFF4EFE6.toInt(),
        0xFFE6F0F5.toInt(),
        0xFFF7E1E4.toInt(),
    )

const val DEFAULT_SOLID_BACKGROUND = 0xFF1C2333.toInt()
const val DEFAULT_IMAGE_DIM = 0.45f

/**
 * Renders the user-chosen static backgrounds. None of them animate, so they cost one draw when shown and
 * nothing per frame afterwards, which makes them the cheapest option on low-end phones.
 */
@Composable
internal fun CustomScreenBackground(
    style: HomeBackgroundStyle,
    modifier: Modifier = Modifier,
) {
    when (style) {
        HomeBackgroundStyle.SOLID -> {
            val color by rememberPreference(HomeBackgroundSolidColorKey, DEFAULT_SOLID_BACKGROUND)
            Box(modifier = modifier.fillMaxSize().background(Color(color)))
        }

        HomeBackgroundStyle.GRADIENT -> {
            val preset by rememberEnumPreference(HomeBackgroundGradientPresetKey, BackgroundGradientPreset.DUSK)
            val brush = remember(preset) { preset.brush() }
            Box(modifier = modifier.fillMaxSize().background(brush))
        }

        HomeBackgroundStyle.IMAGE -> {
            val uri by rememberPreference(HomeBackgroundImageUriKey, "")
            val dim by rememberPreference(HomeBackgroundImageDimKey, DEFAULT_IMAGE_DIM)
            if (uri.isBlank()) return
            val context = LocalContext.current
            // Coil sizes the decode to the layout bounds (screen size), never the full-resolution file.
            val request =
                remember(uri) {
                    ImageRequest.Builder(context).data(uri).crossfade(false).build()
                }
            Box(modifier = modifier.fillMaxSize()) {
                AsyncImage(
                    model = request,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                // Surface-tinted scrim keeps text readable in both light and dark themes.
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = dim.coerceIn(0f, 0.9f))),
                )
            }
        }

        else -> Unit
    }
}
