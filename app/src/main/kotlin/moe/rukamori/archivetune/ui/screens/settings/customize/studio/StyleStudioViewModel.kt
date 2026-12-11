/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.ui.screens.settings.customize.studio

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import moe.rukamori.archivetune.R
import moe.rukamori.archivetune.mods.pack.ModPackRepository
import moe.rukamori.archivetune.mods.pack.ModStyleRepository
import moe.rukamori.archivetune.ui.mods.ModStyle
import moe.rukamori.archivetune.ui.screens.settings.customize.mods.modErrorMessageRes
import javax.inject.Inject

@HiltViewModel
class StyleStudioViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val packs: ModPackRepository,
    private val styles: ModStyleRepository,
) : ViewModel() {
    /** null until the starting draft (saved draft, else the active style) is known. */
    private val draft = MutableStateFlow(savedState.get<String>(DRAFT_KEY)?.let(ModStyle::fromJsonOrNull))
    private val isBusy = MutableStateFlow(false)

    private val effects = Channel<StyleStudioUiEffect>(Channel.BUFFERED)
    val uiEffects: Flow<StyleStudioUiEffect> = effects.receiveAsFlow()

    val uiState: StateFlow<StyleStudioUiState> =
        combine(draft, styles.presets, packs.activeStyle, isBusy) { current, presets, active, busy ->
            StyleStudioUiState(
                draft = current ?: ModStyle.Default,
                presets = presets,
                activeStyleName = active?.name,
                isBusy = busy,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = StyleStudioUiState(),
        )

    init {
        if (draft.value == null) {
            viewModelScope.launch { setDraft(packs.activeStyle.first() ?: ModStyle.Default) }
        }
    }

    fun onIntent(intent: StyleStudioUiIntent) {
        when (intent) {
            is StyleStudioUiIntent.EditDraft -> setDraft(intent.style)
            is StyleStudioUiIntent.AssetPicked ->
                runBusy {
                    styles
                        .importAsset(intent.source, intent.target.kind)
                        .onSuccess { ref -> setDraft(currentDraft().withAsset(intent.target, ref)) }
                        .onFailure(::reportFailure)
                }
            is StyleStudioUiIntent.SavePreset ->
                runBusy {
                    val named = currentDraft().copy(name = intent.name.trim())
                    styles
                        .savePreset(named)
                        .onSuccess {
                            setDraft(named)
                            message(R.string.style_studio_saved, named.name)
                        }.onFailure(::reportFailure)
                }
            is StyleStudioUiIntent.DeletePreset -> runBusy { styles.deletePreset(intent.name).onFailure(::reportFailure) }
            StyleStudioUiIntent.Apply ->
                runBusy {
                    val applied = currentDraft()
                    packs
                        .applyCustom(applied)
                        .onSuccess {
                            message(R.string.style_studio_applied)
                            // Imported files no saved, applied or in-progress style uses are removed.
                            styles.deleteUnusedAssets(listOf(applied) + styles.presets.first())
                        }.onFailure(::reportFailure)
                }
            StyleStudioUiIntent.TurnOff ->
                runBusy {
                    packs.turnOff().onSuccess { message(R.string.style_studio_turned_off) }.onFailure(::reportFailure)
                }
            is StyleStudioUiIntent.Export ->
                runBusy {
                    styles
                        .exportStyle(currentDraft(), intent.target)
                        .onSuccess { message(R.string.style_studio_exported) }
                        .onFailure(::reportFailure)
                }
            is StyleStudioUiIntent.Import ->
                runBusy {
                    styles
                        .importStyle(intent.source)
                        .onSuccess { imported ->
                            setDraft(imported.style)
                            val messageRes =
                                if (imported.hadScript) R.string.style_studio_imported_script_later else R.string.style_studio_imported
                            message(messageRes, imported.style.name)
                        }.onFailure(::reportFailure)
                }
        }
    }

    private fun currentDraft(): ModStyle = draft.value ?: ModStyle.Default

    private fun setDraft(style: ModStyle) {
        val clean = style.sanitized()
        draft.value = clean
        savedState[DRAFT_KEY] = clean.toJson()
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

    private fun message(
        messageRes: Int,
        argument: String? = null,
    ) {
        effects.trySend(StyleStudioUiEffect.Message(messageRes, argument))
    }

    private fun reportFailure(cause: Throwable) {
        message(cause.modErrorMessageRes())
    }

    private companion object {
        const val DRAFT_KEY = "style_studio_draft"
    }
}
