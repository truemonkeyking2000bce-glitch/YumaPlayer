/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.mods.pack

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import moe.rukamori.archivetune.constants.ActiveModPackIdKey
import moe.rukamori.archivetune.constants.ActiveModStyleKey
import moe.rukamori.archivetune.mods.ModFiles
import moe.rukamori.archivetune.mods.androidImageBounds
import moe.rukamori.archivetune.ui.mods.ModStyle
import moe.rukamori.archivetune.utils.PreferenceStore
import moe.rukamori.archivetune.utils.dataStore
import moe.rukamori.archivetune.utils.get
import java.io.File

/** Android entry points for installed mod packs: where they live, and which one is active. */
object ModPacks {
    private const val PACKS_DIR = "packs"

    fun store(context: Context): ModPackStore =
        ModPackStore(
            packsDir = File(ModFiles.root(context), PACKS_DIR),
            refPrefix = PACKS_DIR,
            imageBounds = ::androidImageBounds,
        )

    suspend fun list(context: Context): List<InstalledModPack> = withContext(Dispatchers.IO) { store(context).list() }

    /** Installs or updates a pack from a picked file. An update to the active pack is re-applied. */
    suspend fun install(
        context: Context,
        uri: Uri,
    ): Result<InstalledModPack> =
        withContext(Dispatchers.IO) {
            runCatching {
                val size = querySize(context, uri)
                if (size != null && size > ModPackCodec.MAX_TOTAL_BYTES) throw ModPackException("Pack is too large")
                val input = context.contentResolver.openInputStream(uri) ?: throw ModPackException("Cannot read the file")
                val installed = input.use { store(context).install(it) }
                if (context.dataStore[ActiveModPackIdKey] == installed.id) activate(context, installed)
                installed
            }
        }

    suspend fun export(
        context: Context,
        id: String,
        target: Uri,
    ): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val output = context.contentResolver.openOutputStream(target) ?: throw ModPackException("Cannot write the file")
                output.use { store(context).export(id, it) }
            }
        }

    /** Deletes a pack; if it was active, mods are turned off. */
    suspend fun delete(
        context: Context,
        id: String,
    ): Boolean =
        withContext(Dispatchers.IO) {
            val deleted = store(context).delete(id)
            if (deleted && context.dataStore[ActiveModPackIdKey] == id) turnOff(context)
            deleted
        }

    /** Makes [pack] the one active mod. */
    fun activate(
        context: Context,
        pack: InstalledModPack,
    ) {
        PreferenceStore.launchEdit(context.dataStore) {
            this[ActiveModStyleKey] = pack.style.toJson()
            this[ActiveModPackIdKey] = pack.id
        }
    }

    /** Applies a style made in the studio (not tied to an installed pack). */
    fun activateCustom(
        context: Context,
        style: ModStyle,
    ) {
        PreferenceStore.launchEdit(context.dataStore) {
            this[ActiveModStyleKey] = style.sanitized().toJson()
            this[ActiveModPackIdKey] = ""
        }
    }

    /** Turns every mod off; the app returns to its normal look. Installed packs are kept. */
    fun turnOff(context: Context) {
        PreferenceStore.launchEdit(context.dataStore) {
            this[ActiveModStyleKey] = ""
            this[ActiveModPackIdKey] = ""
        }
    }

    private fun querySize(context: Context, uri: Uri): Long? =
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else null
            }
        }.getOrNull()
}
