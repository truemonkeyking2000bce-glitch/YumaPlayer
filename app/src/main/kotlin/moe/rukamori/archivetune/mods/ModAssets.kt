/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.mods

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import moe.rukamori.archivetune.ui.mods.ModAssetRef
import java.io.File
import java.io.InputStream
import java.util.UUID

/** What an imported asset is for; decides allowed formats and size caps. */
enum class ModAssetKind(
    val extensions: Set<String>,
    val maxBytes: Long,
    val mimeTypes: Array<String>,
) {
    IMAGE(ModAssetRef.IMAGE_EXTENSIONS, 8L * 1024 * 1024, arrayOf("image/*")),
    GIF(ModAssetRef.GIF_EXTENSIONS, 8L * 1024 * 1024, arrayOf("image/gif", "image/webp", "image/png")),
    FONT(
        ModAssetRef.FONT_EXTENSIONS,
        4L * 1024 * 1024,
        arrayOf("font/ttf", "font/otf", "font/opentype", "application/x-font-ttf", "application/x-font-otf", "application/font-sfnt", "application/octet-stream"),
    ),
}

/** Pure checks shared by the studio importer and `.yumamod` import. */
object ModAssetValidation {
    const val MAX_IMAGE_DIMENSION = 4096

    /** The real format of [header] (first bytes of a file), or null if it is not an allowed format. */
    fun sniffExtension(header: ByteArray): String? {
        fun at(i: Int) = if (i < header.size) header[i].toInt() and 0xFF else -1
        fun ascii(start: Int, text: String) = text.indices.all { at(start + it) == text[it].code }
        return when {
            at(0) == 0x89 && ascii(1, "PNG") -> "png"
            at(0) == 0xFF && at(1) == 0xD8 && at(2) == 0xFF -> "jpg"
            ascii(0, "GIF87a") || ascii(0, "GIF89a") -> "gif"
            ascii(0, "RIFF") && ascii(8, "WEBP") -> "webp"
            at(0) == 0x00 && at(1) == 0x01 && at(2) == 0x00 && at(3) == 0x00 -> "ttf"
            ascii(0, "true") -> "ttf"
            ascii(0, "OTTO") -> "otf"
            else -> null
        }
    }

    /** True when the sniffed format is allowed for [kind] (jpeg/jpg are treated as the same). */
    fun isAllowed(sniffed: String?, kind: ModAssetKind): Boolean {
        if (sniffed == null) return false
        if (sniffed == "jpg") return "jpg" in kind.extensions || "jpeg" in kind.extensions
        return sniffed in kind.extensions
    }

    fun isImage(extension: String): Boolean = extension in setOf("png", "jpg", "jpeg", "gif", "webp")

    fun dimensionsOk(width: Int, height: Int): Boolean =
        width in 1..MAX_IMAGE_DIMENSION && height in 1..MAX_IMAGE_DIMENSION

    /**
     * Checks [bytes] as an asset of [kind]: size, real format (magic bytes) and, for images, dimensions.
     * Returns the real extension, or throws [ModException]. [imageBounds] returns (width, height) of
     * an image without decoding it, or null when it cannot be read.
     */
    fun validatedExtension(
        bytes: ByteArray,
        kind: ModAssetKind,
        imageBounds: (ByteArray) -> Pair<Int, Int>?,
    ): String {
        if (bytes.size > kind.maxBytes) throw ModException(ModError.FILE_TOO_LARGE)
        val sniffed = sniffExtension(bytes.copyOf(minOf(bytes.size, 16)))
        if (sniffed == null || !isAllowed(sniffed, kind)) throw ModException(ModError.UNSUPPORTED_FILE_TYPE)
        if (isImage(sniffed)) {
            val bounds = imageBounds(bytes)
            if (bounds == null || !dimensionsOk(bounds.first, bounds.second)) {
                throw ModException(ModError.IMAGE_INVALID)
            }
        }
        return sniffed
    }

    /** Reads at most [maxBytes]; returns null when the stream is larger (so huge files are never buffered). */
    fun readCapped(input: InputStream, maxBytes: Long): ByteArray? {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > maxBytes) return null
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }
}

/** Copies a user-picked file into the mods folder after validating it. Returns the asset reference. */
object ModAssetImporter {
    suspend fun import(
        context: Context,
        uri: Uri,
        kind: ModAssetKind,
    ): Result<String> =
        runModIo(ModError.CANNOT_READ) {
            run {
                val declaredSize = querySize(context, uri)
                if (declaredSize != null && declaredSize > kind.maxBytes) throw ModException(ModError.FILE_TOO_LARGE)
                val bytes =
                    context.contentResolver.openInputStream(uri)?.use { ModAssetValidation.readCapped(it, kind.maxBytes) }
                        ?: throw ModException(ModError.FILE_TOO_LARGE)
                writeValidated(context, bytes, kind)
            }
        }

    /** Validates [bytes] as [kind] and stores them under `custom/`. Shared with pack import. */
    fun writeValidated(
        context: Context,
        bytes: ByteArray,
        kind: ModAssetKind,
    ): String {
        val extension = ModAssetValidation.validatedExtension(bytes, kind, ::androidImageBounds)
        val dir = ModFiles.customDir(context).apply { mkdirs() }
        val name = "${UUID.randomUUID().toString().replace("-", "").take(20)}.$extension"
        File(dir, name).writeBytes(bytes)
        return "${ModFiles.CUSTOM_DIR}/$name"
    }

    private fun querySize(context: Context, uri: Uri): Long? =
        // Advisory early check only: providers may not report a size; real limits apply while reading.
        try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else null
            }
        } catch (_: SecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
}

/** Image dimensions read from the header only (no pixel decode). */
fun androidImageBounds(bytes: ByteArray): Pair<Int, Int>? {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    return if (options.outWidth > 0 && options.outHeight > 0) options.outWidth to options.outHeight else null
}
