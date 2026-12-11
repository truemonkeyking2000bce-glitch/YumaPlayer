/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.mods.pack

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import moe.rukamori.archivetune.constants.ActiveModPackIdKey
import moe.rukamori.archivetune.constants.ActiveModStyleKey
import moe.rukamori.archivetune.mods.ModError
import moe.rukamori.archivetune.mods.ModException
import moe.rukamori.archivetune.mods.ModFiles
import moe.rukamori.archivetune.mods.androidImageBounds
import moe.rukamori.archivetune.ui.mods.ModStyle
import moe.rukamori.archivetune.utils.dataStore
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** Which mod is applied right now. */
data class ActiveMod(
    /** Id of the active installed pack; null when mods are off or a studio style is active. */
    val packId: String?,
    /** Name of the active studio style; null unless a style that is not an installed pack is active. */
    val customStyleName: String?,
) {
    val isOff: Boolean get() = packId == null && customStyleName == null

    companion object {
        val Off = ActiveMod(packId = null, customStyleName = null)
    }
}

/**
 * Installed mod packs and the single active mod. Owns the pack files (through [ModPackStore]) and the two
 * preferences that say what is applied; the rendering side only ever reads the active style.
 */
@Singleton
class ModPackRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val store: ModPackStore by lazy {
        ModPackStore(
            packsDir = File(ModFiles.root(context), PACKS_DIR),
            refPrefix = PACKS_DIR,
            imageBounds = ::androidImageBounds,
        )
    }

    val activeMod: Flow<ActiveMod> =
        context.dataStore.data
            .catch { exception ->
                if (exception is CancellationException) throw exception
                emit(emptyPreferences())
            }.map { preferences ->
                val style = ModStyle.fromJsonOrNull(preferences[ActiveModStyleKey])
                val packId = preferences[ActiveModPackIdKey].orEmpty()
                when {
                    style == null -> ActiveMod.Off
                    packId.isNotBlank() -> ActiveMod(packId = packId, customStyleName = null)
                    else -> ActiveMod(packId = null, customStyleName = style.name)
                }
            }.distinctUntilChanged()

    suspend fun installedPacks(): List<InstalledModPack> = withContext(Dispatchers.IO) { store.list() }

    /** Installs or updates a pack from a picked file. An update to the active pack is re-applied. */
    suspend fun install(uri: Uri): Result<InstalledModPack> =
        modResult {
            val size = querySize(uri)
            if (size != null && size > ModPackCodec.MAX_TOTAL_BYTES) throw ModException(ModError.PACK_TOO_LARGE)
            val input = context.contentResolver.openInputStream(uri) ?: throw ModException(ModError.CANNOT_READ)
            val installed = input.use { store.install(it) }
            if (context.dataStore.data.first()[ActiveModPackIdKey] == installed.id) writeActive(installed.style, installed.id)
            installed
        }

    suspend fun export(
        id: String,
        target: Uri,
    ): Result<Unit> =
        modResult {
            val output = context.contentResolver.openOutputStream(target) ?: throw ModException(ModError.CANNOT_WRITE)
            output.use { store.export(id, it) }
        }

    /** Deletes a pack; if it was the active one, mods are turned off. */
    suspend fun delete(id: String): Result<Unit> =
        modResult {
            if (!store.delete(id)) throw ModException(ModError.PACK_NOT_INSTALLED)
            if (context.dataStore.data.first()[ActiveModPackIdKey] == id) writeActive(style = null, packId = "")
        }

    /** Makes the installed pack [id] the one active mod. */
    suspend fun activate(id: String): Result<Unit> =
        modResult {
            val pack = store.get(id) ?: throw ModException(ModError.PACK_NOT_INSTALLED)
            writeActive(pack.style, pack.id)
        }

    /** Turns every mod off; installed packs are kept. */
    suspend fun turnOff(): Result<Unit> = modResult { writeActive(style = null, packId = "") }

    private suspend fun writeActive(
        style: ModStyle?,
        packId: String,
    ) {
        context.dataStore.edit { preferences ->
            preferences[ActiveModStyleKey] = style?.toJson().orEmpty()
            preferences[ActiveModPackIdKey] = packId
        }
    }

    /** Runs disk work on IO and keeps the failure typed; cancellation is never swallowed. */
    private suspend fun <T> modResult(block: suspend () -> T): Result<T> =
        withContext(Dispatchers.IO) {
            try {
                Result.success(block())
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: ModException) {
                Result.failure(exception)
            } catch (exception: IOException) {
                Result.failure(ModException(ModError.CANNOT_READ).apply { initCause(exception) })
            }
        }

    /** Advisory early check only: providers may not report a size, and the real limits apply while reading. */
    private fun querySize(uri: Uri): Long? =
        try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else null
            }
        } catch (_: SecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }

    private companion object {
        const val PACKS_DIR = "packs"
    }
}
