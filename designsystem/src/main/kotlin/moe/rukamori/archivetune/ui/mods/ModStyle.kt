/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.ui.mods

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * A user- or mod-pack-defined look for lyrics and the playbar. This is the `style.json` of a `.yumamod`
 * file and what the style studio edits. Every field has a safe default and [sanitized] clamps anything a
 * file could set, so a malformed or hostile style can never break rendering.
 *
 * Asset references ([BackgroundSpec.asset], [FontSpec.asset], GIF slots) are relative paths under the
 * app's mods directory, validated by [ModAssetRef.isValid].
 */
@Immutable
@Serializable
data class ModStyle(
    val formatVersion: Int = CURRENT_FORMAT_VERSION,
    val name: String = "",
    val lyrics: LyricsStyleSpec = LyricsStyleSpec(),
    val playbar: PlaybarStyleSpec = PlaybarStyleSpec(),
) {
    fun sanitized(): ModStyle =
        copy(
            formatVersion = CURRENT_FORMAT_VERSION,
            name = name.trim().take(MAX_NAME_LENGTH),
            lyrics = lyrics.sanitized(),
            playbar = playbar.sanitized(),
        )

    /** Every asset this style points at, for export and clean-up. */
    fun assetRefs(): List<String> =
        listOfNotNull(
            lyrics.font.asset,
            lyrics.background.asset,
            playbar.background.asset,
            playbar.thumbGif,
            playbar.decorationGif,
        ).distinct()

    /** Rewrites every asset reference (used when exporting/importing packs). */
    fun mapAssets(transform: (String) -> String?): ModStyle =
        copy(
            lyrics =
                lyrics.copy(
                    font = lyrics.font.copy(asset = lyrics.font.asset?.let(transform)),
                    background = lyrics.background.copy(asset = lyrics.background.asset?.let(transform)),
                ),
            playbar =
                playbar.copy(
                    background = playbar.background.copy(asset = playbar.background.asset?.let(transform)),
                    thumbGif = playbar.thumbGif?.let(transform),
                    decorationGif = playbar.decorationGif?.let(transform),
                ),
        )

    fun toJson(): String = ModStyleJson.encodeToString(serializer(), this)

    companion object {
        const val CURRENT_FORMAT_VERSION = 1
        const val MAX_NAME_LENGTH = 60

        val Default = ModStyle(name = "Default")

        /** Parses and sanitizes; returns null for anything that is not a usable style. */
        fun fromJsonOrNull(json: String?): ModStyle? {
            if (json.isNullOrBlank() || json.length > MAX_JSON_CHARS) return null
            return runCatching { ModStyleJson.decodeFromString(serializer(), json) }
                .getOrNull()
                ?.takeIf { it.formatVersion in 1..CURRENT_FORMAT_VERSION }
                ?.sanitized()
        }

        private const val MAX_JSON_CHARS = 64 * 1024
    }
}

/** Ways lyrics can appear. All are built on the same engine; they differ in tokens, not renderers. */
@Serializable
enum class LyricsPresentation {
    /** The current look: sweep, letter wave, glow, distance blur. */
    @SerialName("classic") CLASSIC,

    /** Word-fill emphasis without letter wave or wobble. */
    @SerialName("karaoke") KARAOKE,

    /** Only the active line is visible, large and centred. */
    @SerialName("focus") FOCUS,

    /** Words appear as they are sung; nothing ahead is shown. */
    @SerialName("typewriter") TYPEWRITER,

    /** Strong glow with a gentle wobble and word pop. */
    @SerialName("glow_pulse") GLOW_PULSE,

    /** Fades only: no wave, wobble, scale or glow. The lightest mode for low-end phones. */
    @SerialName("minimal") MINIMAL,
}

@Serializable
enum class FontSource {
    @SerialName("app") APP,
    @SerialName("sans") SANS,
    @SerialName("serif") SERIF,
    @SerialName("mono") MONO,
    @SerialName("asset") ASSET,
}

@Immutable
@Serializable
data class FontSpec(
    val source: FontSource = FontSource.APP,
    val asset: String? = null,
) {
    fun sanitized(): FontSpec {
        val ref = asset?.takeIf { ModAssetRef.isValid(it, ModAssetRef.FONT_EXTENSIONS) }
        return if (source == FontSource.ASSET && ref == null) FontSpec() else copy(asset = if (source == FontSource.ASSET) ref else null)
    }
}

@Serializable
enum class LyricsAlign {
    /** Keep the app's choice (start, or by singer for duets). */
    @SerialName("auto") AUTO,
    @SerialName("start") START,
    @SerialName("center") CENTER,
    @SerialName("end") END,
}

@Serializable
enum class BackgroundType {
    @SerialName("none") NONE,
    @SerialName("solid") SOLID,
    @SerialName("gradient") GRADIENT,
    @SerialName("image") IMAGE,
    @SerialName("gif") GIF,
}

@Immutable
@Serializable
data class BackgroundSpec(
    val type: BackgroundType = BackgroundType.NONE,
    val colors: List<String> = emptyList(),
    val asset: String? = null,
    /** Scrim over images/GIFs for readability, 0..0.9. */
    val dim: Float = 0.35f,
) {
    fun sanitized(): BackgroundSpec {
        val cleanColors = colors.take(MAX_COLORS).filter { ModColors.parse(it) != null }
        val extensions = if (type == BackgroundType.GIF) ModAssetRef.GIF_EXTENSIONS else ModAssetRef.IMAGE_EXTENSIONS
        val ref = asset?.takeIf { ModAssetRef.isValid(it, extensions) }
        val base = copy(colors = cleanColors, asset = ref, dim = dim.clampOr(0f, 0.9f, 0.35f))
        return when (type) {
            BackgroundType.NONE -> BackgroundSpec()
            BackgroundType.SOLID -> if (cleanColors.isEmpty()) BackgroundSpec() else base.copy(colors = cleanColors.take(1), asset = null)
            BackgroundType.GRADIENT -> if (cleanColors.size < 2) BackgroundSpec() else base.copy(asset = null)
            BackgroundType.IMAGE, BackgroundType.GIF -> if (ref == null) BackgroundSpec() else base.copy(colors = emptyList())
        }
    }

    val isNone: Boolean get() = type == BackgroundType.NONE

    companion object {
        const val MAX_COLORS = 4
    }
}

@Immutable
@Serializable
data class LyricsStyleSpec(
    val presentation: LyricsPresentation = LyricsPresentation.CLASSIC,
    val font: FontSpec = FontSpec(),
    /** Multiplies the user's lyrics text size. */
    val sizeScale: Float = 1f,
    val weight: Int = 700,
    /** Null keeps the user's line spacing. */
    val lineSpacing: Float? = null,
    val align: LyricsAlign = LyricsAlign.AUTO,
    /** Colours as #RRGGBB or #AARRGGBB; null keeps the theme colour. */
    val activeColor: String? = null,
    val inactiveColor: String? = null,
    /** Null keeps the presentation's own inactive alpha. */
    val inactiveAlpha: Float? = null,
    val glowColor: String? = null,
    /** 0 = no glow, 1 = as designed, 2 = double. */
    val glowStrength: Float = 1f,
    /** Null keeps the user's "blur inactive lines" setting. */
    val blur: Boolean? = null,
    val blurStrength: Float = 1f,
    /** 0.5 = half speed, 2 = double speed. */
    val animationSpeed: Float = 1f,
    val background: BackgroundSpec = BackgroundSpec(),
) {
    fun sanitized(): LyricsStyleSpec =
        copy(
            font = font.sanitized(),
            sizeScale = sizeScale.clampOr(0.6f, 1.6f, 1f),
            weight = weight.coerceIn(300, 900) / 100 * 100,
            lineSpacing = lineSpacing?.clampOr(1f, 2f, 1.333f),
            activeColor = activeColor?.takeIf { ModColors.parse(it) != null },
            inactiveColor = inactiveColor?.takeIf { ModColors.parse(it) != null },
            inactiveAlpha = inactiveAlpha?.clampOr(0f, 1f, 0.3f),
            glowColor = glowColor?.takeIf { ModColors.parse(it) != null },
            glowStrength = glowStrength.clampOr(0f, 2f, 1f),
            blurStrength = blurStrength.clampOr(0f, 2f, 1f),
            animationSpeed = animationSpeed.clampOr(0.5f, 2f, 1f),
            background = background.sanitized(),
        )
}

@Immutable
@Serializable
data class PlaybarStyleSpec(
    val background: BackgroundSpec = BackgroundSpec(),
    /** Name of an app slider style (e.g. "Stardust"); null keeps the user's choice. */
    val sliderStyle: String? = null,
    val progressColor: String? = null,
    /** Track thickness multiplier. */
    val thickness: Float = 1f,
    /** GIF slot drawn as the slider thumb. */
    val thumbGif: String? = null,
    /** GIF slot drawn next to the mini player's controls. */
    val decorationGif: String? = null,
) {
    fun sanitized(): PlaybarStyleSpec =
        copy(
            background = background.sanitized(),
            sliderStyle = sliderStyle?.takeIf { it.length <= 32 && it.all(Char::isLetterOrDigit) },
            progressColor = progressColor?.takeIf { ModColors.parse(it) != null },
            thickness = thickness.clampOr(0.75f, 2f, 1f),
            thumbGif = thumbGif?.takeIf { ModAssetRef.isValid(it, ModAssetRef.GIF_EXTENSIONS) },
            decorationGif = decorationGif?.takeIf { ModAssetRef.isValid(it, ModAssetRef.GIF_EXTENSIONS) },
        )
}

/** Rules for asset references inside styles. */
object ModAssetRef {
    val GIF_EXTENSIONS = setOf("gif", "webp", "png")
    val IMAGE_EXTENSIONS = setOf("png", "jpg", "jpeg", "webp", "gif")
    val FONT_EXTENSIONS = setOf("ttf", "otf")
    val ALL_EXTENSIONS = IMAGE_EXTENSIONS + FONT_EXTENSIONS

    private const val MAX_LENGTH = 160
    private val SEGMENT = Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,63}")

    /** Relative, no traversal, no hidden or absolute paths, and an allowed extension. */
    fun isValid(ref: String, extensions: Set<String> = ALL_EXTENSIONS): Boolean {
        if (ref.isEmpty() || ref.length > MAX_LENGTH) return false
        if (ref.startsWith("/") || ref.contains('\\') || ref.contains(':')) return false
        val segments = ref.split('/')
        if (segments.size > 4) return false
        if (segments.any { it == "." || it == ".." || !SEGMENT.matches(it) }) return false
        val extension = ref.substringAfterLast('.', "").lowercase()
        return extension in extensions
    }
}

object ModColors {
    /** Parses #RRGGBB or #AARRGGBB; anything else is null. */
    fun parse(value: String?): Color? {
        val hex = value?.trim()?.removePrefix("#") ?: return null
        if (hex.length != 6 && hex.length != 8) return null
        if (!hex.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) return null
        val argb = hex.toLong(16).let { if (hex.length == 6) it or 0xFF000000L else it }
        return Color(argb.toInt())
    }

    fun format(color: Color): String {
        val argb = (color.alpha * 255f + 0.5f).toInt() shl 24 or
            ((color.red * 255f + 0.5f).toInt() shl 16) or
            ((color.green * 255f + 0.5f).toInt() shl 8) or
            (color.blue * 255f + 0.5f).toInt()
        return "#%08X".format(argb)
    }
}

internal val ModStyleJson =
    Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
        encodeDefaults = false
        prettyPrint = false
    }

private fun Float.clampOr(min: Float, max: Float, fallback: Float): Float = if (isNaN() || isInfinite()) fallback else coerceIn(min, max)
