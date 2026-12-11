/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.mods.pack

import moe.rukamori.archivetune.mods.ModError
import moe.rukamori.archivetune.mods.ModException
import android.content.Context
import android.net.Uri
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import moe.rukamori.archivetune.mods.ModAssetImporter
import moe.rukamori.archivetune.mods.ModAssetKind
import kotlinx.serialization.SerializationException
import moe.rukamori.archivetune.mods.ModFiles
import moe.rukamori.archivetune.mods.runModIo
import moe.rukamori.archivetune.ui.mods.BackgroundSpec
import moe.rukamori.archivetune.ui.mods.BackgroundType
import moe.rukamori.archivetune.ui.mods.FontSource
import moe.rukamori.archivetune.ui.mods.FontSpec
import moe.rukamori.archivetune.ui.mods.LyricsAlign
import moe.rukamori.archivetune.ui.mods.LyricsPresentation
import moe.rukamori.archivetune.ui.mods.LyricsStyleSpec
import moe.rukamori.archivetune.ui.mods.ModStyle
import moe.rukamori.archivetune.ui.mods.PlaybarStyleSpec

/** Result of importing a `.yumamod`; [hadScript] is reported because scripts arrive in a later level. */
class ImportedStyle(
    val style: ModStyle,
    val hadScript: Boolean,
)

/** Moves styles in and out of `.yumamod` files through the system file picker. */
object ModStyleTransfer {
    suspend fun export(
        context: Context,
        style: ModStyle,
        target: Uri,
    ): Result<Unit> =
        runModIo(ModError.CANNOT_WRITE) {
            run {
                val assets = LinkedHashMap<String, ByteArray>()
                val packNames = HashMap<String, String>()
                for (ref in style.assetRefs()) {
                    val file = ModFiles.resolve(context, ref) ?: continue
                    var name = ModPackCodec.ASSETS_PREFIX + file.name
                    var n = 1
                    while (name in assets) name = ModPackCodec.ASSETS_PREFIX + "${n++}_" + file.name
                    assets[name] = file.readBytes()
                    packNames[ref] = name
                }
                val packStyle = style.mapAssets { packNames[it] }
                val displayName = style.name.ifBlank { "My style" }
                val manifest = ModManifest(id = ModPackCodec.idFromName(displayName), name = displayName)
                val output = context.contentResolver.openOutputStream(target) ?: throw ModException(ModError.CANNOT_WRITE)
                output.use { ModPackCodec.write(it, manifest, packStyle, assets) }
            }
        }

    suspend fun import(
        context: Context,
        source: Uri,
    ): Result<ImportedStyle> =
        runModIo(ModError.CANNOT_READ) {
            run {
                val input = context.contentResolver.openInputStream(source) ?: throw ModException(ModError.CANNOT_READ)
                val pack = input.use { ModPackCodec.read(it) }
                val kinds = assetKinds(pack.style)
                val stored = HashMap<String, String>()
                for ((name, bytes) in pack.assets) {
                    val kind = kinds[name] ?: continue
                    // Same validation as a file picked in the studio: real format, size and dimensions.
                    stored[name] = ModAssetImporter.writeValidated(context, bytes, kind)
                }
                val style =
                    pack.style
                        .mapAssets { stored[it] }
                        .copy(name = pack.manifest.name)
                        .sanitized()
                ImportedStyle(style = style, hadScript = pack.script != null)
            }
        }

    /** The validation kind for each asset, by where the style uses it. */
    internal fun assetKinds(style: ModStyle): Map<String, ModAssetKind> {
        val kinds = HashMap<String, ModAssetKind>()
        style.lyrics.font.asset?.let { kinds[it] = ModAssetKind.FONT }
        listOfNotNull(style.lyrics.background.asset, style.playbar.background.asset).forEach { kinds.putIfAbsent(it, ModAssetKind.IMAGE) }
        listOfNotNull(style.playbar.thumbGif, style.playbar.decorationGif).forEach { kinds.putIfAbsent(it, ModAssetKind.GIF) }
        return kinds
    }
}

/** The user's saved presets, stored as a JSON list in preferences. */
object ModStylePresets {
    const val MAX_PRESETS = 40

    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; encodeDefaults = false }
    private val serializer = ListSerializer(ModStyle.serializer())

    fun decode(raw: String?): List<ModStyle> =
        if (raw.isNullOrBlank()) {
            emptyList()
        } else {
            // Damaged preset data falls back to "no presets" rather than breaking the studio.
            try {
                json.decodeFromString(serializer, raw)
            } catch (_: SerializationException) {
                emptyList()
            } catch (_: IllegalArgumentException) {
                emptyList()
            }
                .map { it.sanitized() }
                .take(MAX_PRESETS)
        }

    fun encode(presets: List<ModStyle>): String = json.encodeToString(serializer, presets.take(MAX_PRESETS).map { it.sanitized() })

    /** Adds or replaces (by name) a preset, newest first. */
    fun upsert(
        presets: List<ModStyle>,
        style: ModStyle,
    ): List<ModStyle> {
        val clean = style.sanitized()
        return (listOf(clean) + presets.filterNot { it.name.equals(clean.name, ignoreCase = true) }).take(MAX_PRESETS)
    }
}

/** Presets that ship with the app. Names are original; no third-party themes are reproduced. */
object BuiltInModStyles {
    val All: List<ModStyle> =
        listOf(
            ModStyle(name = "Default"),
            ModStyle(
                name = "Neon Night",
                lyrics =
                    LyricsStyleSpec(
                        presentation = LyricsPresentation.GLOW_PULSE,
                        activeColor = "#FFF5FBFF",
                        glowColor = "#FF22E4FF",
                        glowStrength = 1.6f,
                        background = BackgroundSpec(BackgroundType.GRADIENT, colors = listOf("#FF0A0F2C", "#FF2A0B3D", "#FF061A2B")),
                    ),
                playbar = PlaybarStyleSpec(progressColor = "#FF22E4FF", sliderStyle = "Stardust"),
            ),
            ModStyle(
                name = "Paper",
                lyrics =
                    LyricsStyleSpec(
                        presentation = LyricsPresentation.MINIMAL,
                        font = FontSpec(FontSource.SERIF),
                        weight = 600,
                        activeColor = "#FF2B2620",
                        inactiveColor = "#FF7A7064",
                        background = BackgroundSpec(BackgroundType.SOLID, colors = listOf("#FFF3EDE2")),
                    ),
                playbar = PlaybarStyleSpec(progressColor = "#FF8A6F4E", sliderStyle = "Simple"),
            ),
            ModStyle(
                name = "Spotlight",
                lyrics = LyricsStyleSpec(presentation = LyricsPresentation.FOCUS, sizeScale = 1.15f, glowStrength = 1.3f),
            ),
            ModStyle(
                name = "Typewriter",
                lyrics =
                    LyricsStyleSpec(
                        presentation = LyricsPresentation.TYPEWRITER,
                        font = FontSpec(FontSource.MONO),
                        weight = 500,
                        align = LyricsAlign.START,
                        glowStrength = 0.4f,
                    ),
            ),
            ModStyle(
                name = "Karaoke Bar",
                lyrics =
                    LyricsStyleSpec(
                        presentation = LyricsPresentation.KARAOKE,
                        activeColor = "#FFFFE14D",
                        glowColor = "#FFFF3DA5",
                        glowStrength = 1.4f,
                        weight = 800,
                    ),
                playbar = PlaybarStyleSpec(progressColor = "#FFFF3DA5", thickness = 1.4f),
            ),
        )
}
