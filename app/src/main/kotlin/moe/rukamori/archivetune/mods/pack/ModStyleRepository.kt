/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.mods.pack

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import moe.rukamori.archivetune.constants.ModStylePresetsKey
import moe.rukamori.archivetune.mods.ModAssetImporter
import moe.rukamori.archivetune.mods.ModAssetKind
import moe.rukamori.archivetune.mods.ModError
import moe.rukamori.archivetune.mods.ModFiles
import moe.rukamori.archivetune.mods.runModIo
import moe.rukamori.archivetune.ui.mods.ModStyle
import moe.rukamori.archivetune.utils.dataStore
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The studio's data: saved presets, imported asset files, and `.yumamod` export/import of a single
 * style. Which style is *active* is owned by [ModPackRepository].
 */
@Singleton
class ModStyleRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    val presets: Flow<List<ModStyle>> =
        context.dataStore.data
            .catch { exception ->
                if (exception is CancellationException) throw exception
                emit(emptyPreferences())
            }.map { preferences -> ModStylePresets.decode(preferences[ModStylePresetsKey]) }
            .distinctUntilChanged()

    suspend fun savePreset(style: ModStyle): Result<Unit> =
        runModIo(ModError.CANNOT_WRITE) { editPresets { ModStylePresets.upsert(it, style) } }

    suspend fun deletePreset(name: String): Result<Unit> =
        runModIo(ModError.CANNOT_WRITE) { editPresets { presets -> presets.filterNot { it.name == name } } }

    /** Copies a picked file into the mods folder after validation; returns its asset reference. */
    suspend fun importAsset(
        uri: Uri,
        kind: ModAssetKind,
    ): Result<String> = ModAssetImporter.import(context, uri, kind)

    suspend fun exportStyle(
        style: ModStyle,
        target: Uri,
    ): Result<Unit> = ModStyleTransfer.export(context, style, target)

    /** Imports a `.yumamod` as a saved preset. */
    suspend fun importStyle(source: Uri): Result<ImportedStyle> =
        ModStyleTransfer.import(context, source).onSuccess { imported -> savePreset(imported.style) }

    /** Deletes imported files that none of [keep] still uses. */
    suspend fun deleteUnusedAssets(keep: List<ModStyle>): Result<Unit> =
        runModIo(ModError.CANNOT_WRITE) {
            val used = keep.flatMap { it.assetRefs() }.mapNotNull { ModFiles.resolve(context, it)?.canonicalPath }.toSet()
            ModFiles.customDir(context).listFiles()?.forEach { file ->
                if (file.isFile && file.canonicalPath !in used) file.delete()
            }
        }

    private suspend fun editPresets(transform: (List<ModStyle>) -> List<ModStyle>) {
        context.dataStore.edit { preferences ->
            val current = ModStylePresets.decode(preferences[ModStylePresetsKey])
            preferences[ModStylePresetsKey] = ModStylePresets.encode(transform(current))
        }
    }

}
