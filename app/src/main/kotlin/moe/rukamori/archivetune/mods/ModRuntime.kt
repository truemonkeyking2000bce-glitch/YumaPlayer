/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.mods

import android.content.Context
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.decode.BitmapFactoryDecoder
import coil3.gif.AnimatedImageDecoder
import coil3.gif.GifDecoder
import coil3.memory.MemoryCache
import coil3.request.ImageRequest
import coil3.request.crossfade
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import moe.rukamori.archivetune.LocalAnimationIntensity
import moe.rukamori.archivetune.constants.ActiveModStyleKey
import moe.rukamori.archivetune.constants.AnimationIntensity
import moe.rukamori.archivetune.ui.mods.BackgroundSpec
import moe.rukamori.archivetune.ui.mods.BackgroundType
import moe.rukamori.archivetune.ui.mods.FontSource
import moe.rukamori.archivetune.ui.mods.FontSpec
import moe.rukamori.archivetune.ui.mods.ModAssetRef
import moe.rukamori.archivetune.ui.mods.ModStyle
import moe.rukamori.archivetune.ui.mods.parsedColors
import moe.rukamori.archivetune.ui.motion.rememberPowerSaveMode
import moe.rukamori.archivetune.utils.rememberPreference
import timber.log.Timber
import java.io.File

/** The style currently applied to lyrics and the playbar; null means mods are off. */
val LocalActiveModStyle = compositionLocalOf<ModStyle?> { null }

/** Reads the active style from preferences (parsed and sanitized once per change). */
@Composable
fun rememberActiveModStyle(): ModStyle? {
    val (json) = rememberPreference(ActiveModStyleKey, "")
    return remember(json) { ModStyle.fromJsonOrNull(json) }
}

/** Where mod assets live. Every reference is resolved inside [root], never outside it. */
object ModFiles {
    private const val ROOT_DIR = "mods"
    const val CUSTOM_DIR = "custom"

    fun root(context: Context): File = File(context.filesDir, ROOT_DIR)

    fun customDir(context: Context): File = File(root(context), CUSTOM_DIR)

    /** The file for [ref], or null if the ref is invalid, escapes the mods folder, or does not exist. */
    fun resolve(context: Context, ref: String?): File? {
        if (ref == null || !ModAssetRef.isValid(ref)) return null
        return runCatching {
            val root = root(context).canonicalFile
            val file = File(root, ref).canonicalFile
            file.takeIf { it.path.startsWith(root.path + File.separator) && it.isFile }
        }.getOrNull()
    }
}

/**
 * Image loader dedicated to mod assets, so GIF decoding never affects album art elsewhere. It keeps a
 * small memory cache and decodes at the size of the slot that shows the image.
 */
object ModImageLoader {
    @Volatile
    private var instance: ImageLoader? = null

    fun get(context: Context): ImageLoader =
        instance ?: synchronized(this) {
            instance ?: ImageLoader
                .Builder(context.applicationContext)
                .components {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        add(AnimatedImageDecoder.Factory())
                    } else {
                        add(GifDecoder.Factory())
                    }
                }.memoryCache {
                    MemoryCache.Builder().maxSizePercent(context.applicationContext, MEMORY_CACHE_FRACTION).build()
                }.build()
                .also { instance = it }
        }

    private const val MEMORY_CACHE_FRACTION = 0.04
}

/**
 * Whether mod GIFs may animate right now: not when animations are Off, and not under battery saver.
 * Callers also stop composing their image when off-screen, which stops decoding entirely.
 */
@Composable
fun rememberModAnimationAllowed(): Boolean {
    val intensity = LocalAnimationIntensity.current
    val powerSave = rememberPowerSaveMode()
    return intensity != AnimationIntensity.OFF && !powerSave
}

private const val FRAMES_CACHE_EXTRA = "mod_frames"

/** Shows a mod image or GIF. When [animate] is false the first frame is decoded as a still image. */
@Composable
fun ModImage(
    ref: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    animate: Boolean = rememberModAnimationAllowed(),
) {
    val context = LocalContext.current
    val file = remember(ref) { ModFiles.resolve(context, ref) } ?: return
    val request =
        remember(file, animate) {
            ImageRequest
                .Builder(context)
                .data(file)
                .crossfade(false)
                // The still first frame is a cached bitmap. Without a separate key, a later animated
                // request for the same file hit that cached still frame and the GIF never played.
                .memoryCacheKeyExtra(FRAMES_CACHE_EXTRA, if (animate) "animated" else "still")
                .apply { if (!animate) decoderFactory(BitmapFactoryDecoder.Factory()) }
                .build()
        }
    AsyncImage(
        model = request,
        imageLoader = ModImageLoader.get(context),
        contentDescription = null,
        contentScale = contentScale,
        modifier = modifier,
    )
}

/** Draws a style background (solid, gradient, image or GIF with a readability scrim). */
@Composable
fun ModBackground(
    spec: BackgroundSpec?,
    modifier: Modifier = Modifier,
    animate: Boolean = rememberModAnimationAllowed(),
) {
    if (spec == null || spec.isNone) return
    when (spec.type) {
        BackgroundType.SOLID -> {
            val color = spec.parsedColors().firstOrNull() ?: return
            Box(modifier = modifier.background(color))
        }

        BackgroundType.GRADIENT -> {
            val colors = spec.parsedColors()
            if (colors.size < 2) return
            val brush = remember(colors) { Brush.verticalGradient(colors) }
            Box(modifier = modifier.background(brush))
        }

        BackgroundType.IMAGE, BackgroundType.GIF -> {
            Box(modifier = modifier) {
                ModImage(
                    ref = spec.asset,
                    modifier = Modifier.fillMaxSize(),
                    animate = animate && spec.type == BackgroundType.GIF,
                )
                if (spec.dim > 0f) {
                    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = spec.dim)))
                }
            }
        }

        BackgroundType.NONE -> Unit
    }
}

/** Resolves a style font; null keeps the app's lyrics font. Asset fonts load off the main thread once. */
@Composable
fun rememberModFontFamily(spec: FontSpec?): FontFamily? {
    val context = LocalContext.current
    return when (spec?.source) {
        null, FontSource.APP -> null
        FontSource.SANS -> FontFamily.SansSerif
        FontSource.SERIF -> FontFamily.Serif
        FontSource.MONO -> FontFamily.Monospace
        FontSource.ASSET -> {
            val loaded by produceState<FontFamily?>(initialValue = null, spec.asset) {
                value =
                    withContext(Dispatchers.IO) {
                        val file = ModFiles.resolve(context, spec.asset) ?: return@withContext null
                        runCatching { FontFamily(Font(file)) }
                            .onFailure { Timber.w(it, "Mod font failed to load") }
                            .getOrNull()
                    }
            }
            loaded
        }
    }
}
