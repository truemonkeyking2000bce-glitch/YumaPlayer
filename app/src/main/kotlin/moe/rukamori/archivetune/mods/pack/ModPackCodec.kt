/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.mods.pack

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import moe.rukamori.archivetune.mods.ModAssetValidation
import moe.rukamori.archivetune.ui.mods.ModAssetRef
import moe.rukamori.archivetune.ui.mods.ModStyle
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** `manifest.json` of a `.yumamod` pack. */
@Serializable
data class ModManifest(
    val formatVersion: Int = ModPackCodec.FORMAT_VERSION,
    val id: String,
    val name: String,
    val version: String = "1.0",
    val author: String = "",
    val description: String = "",
    val hasScript: Boolean = false,
) {
    fun sanitized(): ModManifest =
        copy(
            id = id.trim().take(64),
            name = name.trim().take(ModStyle.MAX_NAME_LENGTH),
            version = version.trim().take(24),
            author = author.trim().take(60),
            description = description.trim().take(400),
        )

    val isIdValid: Boolean get() = ID_PATTERN.matches(id)

    companion object {
        val ID_PATTERN = Regex("[a-z0-9][a-z0-9._-]{0,63}")
    }
}

/** A pack read into memory. Asset refs in [style] are pack-relative (`assets/<name>`). */
class ModPackContents(
    val manifest: ModManifest,
    val style: ModStyle,
    val assets: Map<String, ByteArray>,
    val script: String?,
)

class ModPackException(message: String) : Exception(message)

/**
 * Reads and writes `.yumamod` files: a zip with `manifest.json`, `style.json`, `assets/` and an optional
 * `script.js`. Reading is defensive: entry names are validated before anything is buffered, sizes are
 * enforced while decompressing (so a zip bomb stops early), and unexpected files are ignored, never
 * extracted.
 */
object ModPackCodec {
    const val FORMAT_VERSION = 1
    const val EXTENSION = "yumamod"
    const val MANIFEST = "manifest.json"
    const val STYLE = "style.json"
    const val SCRIPT = "script.js"
    const val ASSETS_PREFIX = "assets/"

    const val MAX_ENTRIES = 64
    const val MAX_ENTRY_BYTES = 8L * 1024 * 1024
    const val MAX_TOTAL_BYTES = 20L * 1024 * 1024
    const val MAX_JSON_BYTES = 64L * 1024
    const val MAX_SCRIPT_BYTES = 256L * 1024

    private val json =
        Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
            encodeDefaults = false
            prettyPrint = true
        }

    /** True for `assets/<file>` names this codec will extract. */
    fun isAssetEntry(name: String): Boolean =
        name.startsWith(ASSETS_PREFIX) &&
            name.count { it == '/' } == 1 &&
            ModAssetRef.isValid(name)

    fun read(input: InputStream): ModPackContents {
        var manifest: ModManifest? = null
        var style: ModStyle? = null
        var script: String? = null
        val assets = LinkedHashMap<String, ByteArray>()
        val seen = HashSet<String>()
        var entries = 0
        var total = 0L

        ZipInputStream(input).use { zip ->
            while (true) {
                val entry: ZipEntry = zip.nextEntry ?: break
                val name = entry.name
                if (++entries > MAX_ENTRIES) throw ModPackException("Pack has too many files")
                if (name.contains("..") || name.startsWith("/") || name.contains('\\') || name.contains(':')) {
                    throw ModPackException("Pack contains an unsafe path")
                }
                if (entry.isDirectory) continue
                if (!seen.add(name)) throw ModPackException("Pack contains duplicate files")

                val limit =
                    when {
                        name == MANIFEST || name == STYLE -> MAX_JSON_BYTES
                        name == SCRIPT -> MAX_SCRIPT_BYTES
                        isAssetEntry(name) -> MAX_ENTRY_BYTES
                        else -> {
                            // Unknown files (READMEs, OS metadata) are skipped, never extracted.
                            continue
                        }
                    }
                val bytes = ModAssetValidation.readCapped(zip, limit) ?: throw ModPackException("A file in the pack is too large")
                total += bytes.size
                if (total > MAX_TOTAL_BYTES) throw ModPackException("Pack is too large")

                when (name) {
                    MANIFEST -> manifest = runCatching { json.decodeFromString(ModManifest.serializer(), bytes.decodeToString()) }.getOrNull()
                        ?: throw ModPackException("manifest.json is not valid")
                    STYLE -> style = ModStyle.fromJsonOrNull(bytes.decodeToString()) ?: throw ModPackException("style.json is not valid")
                    SCRIPT -> script = bytes.decodeToString()
                    else -> assets[name] = bytes
                }
            }
        }

        val cleanManifest = manifest?.sanitized() ?: throw ModPackException("Pack has no manifest.json")
        if (cleanManifest.formatVersion !in 1..FORMAT_VERSION) throw ModPackException("Pack needs a newer app version")
        if (!cleanManifest.isIdValid) throw ModPackException("Pack id is not valid")
        val cleanStyle = style ?: throw ModPackException("Pack has no style.json")
        // Keep only refs that point at an asset actually in the pack.
        val linkedStyle = cleanStyle.mapAssets { ref -> ref.takeIf { it in assets } }.sanitized()
        val used = linkedStyle.assetRefs().toSet()
        return ModPackContents(
            manifest = cleanManifest,
            style = linkedStyle,
            assets = assets.filterKeys { it in used },
            script = script,
        )
    }

    /** Writes a pack. [assets] keys must be `assets/<file>` names referenced by [style]. */
    fun write(
        output: OutputStream,
        manifest: ModManifest,
        style: ModStyle,
        assets: Map<String, ByteArray>,
        script: String? = null,
    ) {
        require(assets.keys.all(::isAssetEntry)) { "Invalid asset name" }
        ZipOutputStream(output).use { zip ->
            zip.putNextEntry(ZipEntry(MANIFEST))
            zip.write(json.encodeToString(ModManifest.serializer(), manifest.sanitized()).encodeToByteArray())
            zip.closeEntry()
            zip.putNextEntry(ZipEntry(STYLE))
            zip.write(style.sanitized().toJson().encodeToByteArray())
            zip.closeEntry()
            for ((name, bytes) in assets) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
            if (script != null) {
                zip.putNextEntry(ZipEntry(SCRIPT))
                zip.write(script.encodeToByteArray())
                zip.closeEntry()
            }
        }
    }

    /** Builds a pack id from a display name, e.g. "Neon Night!" → "neon-night". */
    fun idFromName(name: String): String {
        val slug = name.lowercase().map { if (it.isLetterOrDigit() && it.code < 128) it else '-' }.joinToString("")
            .split('-').filter { it.isNotEmpty() }.joinToString("-").take(48)
        return slug.ifEmpty { "style" }
    }
}
