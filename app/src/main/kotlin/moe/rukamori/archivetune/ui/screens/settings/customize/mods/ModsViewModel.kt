/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.ui.screens.settings.customize.mods

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import moe.rukamori.archivetune.R
import moe.rukamori.archivetune.mods.pack.ActiveMod
import moe.rukamori.archivetune.mods.pack.InstalledModPack
import moe.rukamori.archivetune.mods.pack.ModPackRepository
import java.io.IOException
import javax.inject.Inject

@HiltViewModel
class ModsViewModel @Inject constructor(
    private val repository: ModPackRepository,
) : ViewModel() {
    /** null = not loaded yet. */
    private val installed = MutableStateFlow<List<InstalledModPack>?>(null)
    private val loadFailed = MutableStateFlow(false)
    private val isBusy = MutableStateFlow(false)

    private val effects = Channel<ModsUiEffect>(Channel.BUFFERED)
    val uiEffects: Flow<ModsUiEffect> = effects.receiveAsFlow()

    val uiState: StateFlow<ModsUiState> =
        combine(installed, loadFailed, repository.activeMod, isBusy) { packs, failed, active, busy ->
            ModsUiState(
                list = listState(packs, failed, active),
                isOff = active.isOff,
                customStyleName = active.customStyleName,
                isBusy = busy,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ModsUiState(),
        )

    init {
        refresh()
    }

    fun onIntent(intent: ModsUiIntent) {
        when (intent) {
            is ModsUiIntent.Install ->
                runBusy {
                    repository
                        .install(intent.source)
                        .onSuccess { pack ->
                            refresh()
                            effects.send(ModsUiEffect.Message(R.string.mods_installed_toast, pack.manifest.name))
                        }.onFailure(::reportFailure)
                }
            is ModsUiIntent.Activate -> runBusy { repository.activate(intent.packId).onFailure(::reportFailure) }
            ModsUiIntent.TurnOff -> runBusy { repository.turnOff().onFailure(::reportFailure) }
            is ModsUiIntent.Export ->
                runBusy {
                    repository
                        .export(intent.packId, intent.target)
                        .onSuccess { effects.send(ModsUiEffect.Message(R.string.mods_exported_toast)) }
                        .onFailure(::reportFailure)
                }
            is ModsUiIntent.Delete ->
                runBusy {
                    val name = installed.value?.firstOrNull { it.id == intent.packId }?.manifest?.name
                    repository
                        .delete(intent.packId)
                        .onSuccess { effects.send(ModsUiEffect.Message(R.string.mods_deleted_toast, name ?: intent.packId)) }
                        .onFailure(::reportFailure)
                    refresh()
                }
            ModsUiIntent.Retry -> refresh()
        }
    }

    private fun refresh() {
        viewModelScope.launch {
            try {
                installed.value = repository.installedPacks()
                loadFailed.value = false
            } catch (_: IOException) {
                loadFailed.value = true
            } catch (_: SecurityException) {
                loadFailed.value = true
            }
        }
    }

    /** One file operation at a time: a second tap while busy is ignored rather than queued. */
    private fun runBusy(block: suspend () -> Unit) {
        if (isBusy.value) return
        isBusy.value = true
        viewModelScope.launch {
            try {
                block()
            } finally {
                isBusy.value = false
            }
        }
    }

    private fun reportFailure(cause: Throwable) {
        effects.trySend(ModsUiEffect.Message(cause.modErrorMessageRes()))
    }

    private fun listState(
        packs: List<InstalledModPack>?,
        failed: Boolean,
        active: ActiveMod,
    ): ModPackListState =
        when {
            failed -> ModPackListState.Error
            packs == null -> ModPackListState.Loading
            packs.isEmpty() -> ModPackListState.Empty
            else -> ModPackListState.Success(packs.map { it.toUiModel(isActive = it.id == active.packId) })
        }
}

internal fun InstalledModPack.toUiModel(isActive: Boolean): ModPackUiModel =
    ModPackUiModel(
        id = id,
        name = manifest.name.ifBlank { id },
        version = manifest.version,
        author = manifest.author,
        description = manifest.description,
        hasScript = hasScript,
        isActive = isActive,
    )
