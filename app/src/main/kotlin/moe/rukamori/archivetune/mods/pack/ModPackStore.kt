/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.mods.pack

import androidx.compose.runtime.Immutable
import kotlinx.serialization.json.Json
import moe.rukamori.archivetune.mods.ModError
import moe.rukamori.archivetune.mods.ModException
import moe.rukamori.archivetune.mods.ModAssetValidation
import moe.rukamori.archivetune.ui.mods.ModStyle
import java.io.File
import java.io.IOException
import kotlinx.serialization.SerializationException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

/** A mod pack installed on this device. Asset refs in [style] are relative to the mods folder. */
@Immutable
data class InstalledModPack(
    val manifest: ModManifest,
    val style: ModStyle,
    val sizeBytes: Long,
) {
    val id: String get() = manifest.id
    val hasScript: Boolean get() = manifest.hasScript
}

/**
 * Installed mod packs, one folder per pack id under [packsDir]:
 * `manifest.json`, `style.json`, `assets/` and an optional `script.js` (stored for scripted mods; this
 * class never runs it).
 *
 * Installing validates everything before it touches the final folder: the pack is read with
 * [ModPackCodec] (path, size and count limits), every asset is checked by content, assets are stored
 * under generated names, and the pack is written to a temporary folder that replaces the old one only
 * when complete. A failed install leaves any existing version untouched.
 *
 * @param refPrefix how refs to this folder look from the mods root (e.g. `packs`).
 * @param imageBounds returns an image's (width, height) without decoding pixels, or null if unreadable.
 */
class ModPackStore(
    private val packsDir: File,
    private val refPrefix: String,
    private val imageBounds: (ByteArray) -> Pair<Int, Int>?,
) {
    private val json =
        Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
            encodeDefaults = false
        }

    /** Installed packs, by name. Broken folders are skipped; stale temporary folders are removed. */
    fun list(): List<InstalledModPack> {
        val dirs = packsDir.listFiles() ?: return emptyList()
        dirs.filter { it.isDirectory && it.name.startsWith(TEMP_PREFIX) }.forEach { it.deleteRecursively() }
        return dirs
            .filter { it.isDirectory && ModManifest.ID_PATTERN.matches(it.name) }
            .mapNotNull { load(it) }
            .sortedBy { it.manifest.name.lowercase() }
    }

    fun get(id: String): InstalledModPack? = packDir(id)?.takeIf { it.isDirectory }?.let(::load)

    /**
     * Installs (or updates) a pack from a `.yumamod` stream.
     * @throws ModException with the typed cause.
     */
    fun install(input: InputStream): InstalledModPack {
        val pack = ModPackCodec.read(input)
        val id = pack.manifest.id
        val finalDir = packDir(id) ?: throw ModException(ModError.PACK_BAD_ID)
        if (!finalDir.exists() && (list().size >= MAX_PACKS)) throw ModException(ModError.TOO_MANY_PACKS)

        // Validate every asset by content, and give each a generated name with its real extension.
        val kinds = ModStyleTransfer.assetKinds(pack.style)
        val storedNames = LinkedHashMap<String, String>()
        val storedBytes = LinkedHashMap<String, ByteArray>()
        var index = 0
        for ((packName, bytes) in pack.assets) {
            val kind = kinds[packName] ?: continue
            val extension = ModAssetValidation.validatedExtension(bytes, kind, imageBounds)
            val stored = "a${index++}.$extension"
            storedNames[packName] = stored
            storedBytes[stored] = bytes
        }
        val style =
            pack.style
                .mapAssets { ref -> storedNames[ref]?.let { "$refPrefix/$id/$ASSETS_DIR/$it" } }
                .copy(name = pack.manifest.name)
                .sanitized()
        val manifest = pack.manifest.copy(hasScript = pack.script != null)

        packsDir.mkdirs()
        val temp = File(packsDir, "$TEMP_PREFIX$id-${UUID.randomUUID().toString().take(8)}")
        try {
            File(temp, ASSETS_DIR).mkdirs()
            File(temp, ModPackCodec.MANIFEST).writeText(json.encodeToString(ModManifest.serializer(), manifest))
            File(temp, ModPackCodec.STYLE).writeText(style.toJson())
            for ((name, bytes) in storedBytes) File(File(temp, ASSETS_DIR), name).writeBytes(bytes)
            pack.script?.let { File(temp, ModPackCodec.SCRIPT).writeText(it) }

            if (finalDir.exists() && !finalDir.deleteRecursively()) throw ModException(ModError.CANNOT_WRITE)
            if (!temp.renameTo(finalDir)) throw ModException(ModError.CANNOT_WRITE)
        } finally {
            if (temp.exists()) temp.deleteRecursively()
        }
        return load(finalDir) ?: throw ModException(ModError.PACK_DAMAGED)
    }

    fun delete(id: String): Boolean = packDir(id)?.takeIf { it.isDirectory }?.deleteRecursively() == true

    /** Writes an installed pack back out as a `.yumamod`. */
    fun export(
        id: String,
        output: OutputStream,
    ) {
        val dir = packDir(id)?.takeIf { it.isDirectory } ?: throw ModException(ModError.PACK_NOT_INSTALLED)
        val pack = load(dir) ?: throw ModException(ModError.PACK_DAMAGED)
        val prefix = "$refPrefix/$id/"
        val assets = LinkedHashMap<String, ByteArray>()
        val packStyle =
            pack.style.mapAssets { ref ->
                val relative = ref.removePrefix(prefix).takeIf { it != ref && ModPackCodec.isAssetEntry(it) } ?: return@mapAssets null
                val file = File(dir, relative).takeIf { it.isFile } ?: return@mapAssets null
                assets[relative] = file.readBytes()
                relative
            }
        val script = File(dir, ModPackCodec.SCRIPT).takeIf { it.isFile }?.readText()
        ModPackCodec.write(output, pack.manifest, packStyle, assets, script)
    }

    /** The stored script of a pack, for the scripted-mods runtime. */
    fun script(id: String): String? =
        packDir(id)
            ?.let { File(it, ModPackCodec.SCRIPT) }
            ?.takeIf { it.isFile && it.length() <= ModPackCodec.MAX_SCRIPT_BYTES }
            ?.readText()

    /** A damaged or half-written pack folder reads as "not installed" so the list never breaks. */
    private fun load(dir: File): InstalledModPack? =
        try {
            val manifestFile = File(dir, ModPackCodec.MANIFEST)
            val styleFile = File(dir, ModPackCodec.STYLE)
            if (manifestFile.length() > ModPackCodec.MAX_JSON_BYTES || styleFile.length() > ModPackCodec.MAX_JSON_BYTES) return null
            val manifest = json.decodeFromString(ModManifest.serializer(), manifestFile.readText()).sanitized()
            if (manifest.id != dir.name) return null
            val style = ModStyle.fromJsonOrNull(styleFile.readText()) ?: return null
            InstalledModPack(
                manifest = manifest.copy(hasScript = File(dir, ModPackCodec.SCRIPT).isFile),
                style = style,
                sizeBytes = dir.walkTopDown().filter { it.isFile }.sumOf { it.length() },
            )
        } catch (_: IOException) {
            null
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }

    /** The folder for [id], only if the id is valid and stays directly inside [packsDir]. */
    private fun packDir(id: String): File? {
        if (!ModManifest.ID_PATTERN.matches(id) || id.contains("..")) return null
        val dir = File(packsDir, id)
        return dir.takeIf { it.canonicalFile.parentFile == packsDir.canonicalFile }
    }

    companion object {
        const val MAX_PACKS = 40
        const val ASSETS_DIR = "assets"
        private const val TEMP_PREFIX = ".installing-"
    }
}
