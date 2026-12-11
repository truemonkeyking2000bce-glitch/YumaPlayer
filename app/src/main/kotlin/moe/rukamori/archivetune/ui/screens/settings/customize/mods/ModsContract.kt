/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.ui.screens.settings.customize.mods

import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable

/** One installed pack as the Mods list shows it. */
@Immutable
data class ModPackUiModel(
    val id: String,
    val name: String,
    val version: String,
    val author: String,
    val description: String,
    val hasScript: Boolean,
    val isActive: Boolean,
)

sealed interface ModPackListState {
    data object Loading : ModPackListState

    data object Empty : ModPackListState

    data object Error : ModPackListState

    @Immutable
    data class Success(val packs: List<ModPackUiModel>) : ModPackListState
}

@Immutable
data class ModsUiState(
    val list: ModPackListState = ModPackListState.Loading,
    /** True when no mod of any kind is applied. */
    val isOff: Boolean = true,
    /** Set while a studio style (not an installed pack) is the active mod. */
    val customStyleName: String? = null,
    val isBusy: Boolean = false,
)

sealed interface ModsUiIntent {
    data class Install(val source: Uri) : ModsUiIntent

    data class Activate(val packId: String) : ModsUiIntent

    data object TurnOff : ModsUiIntent

    data class Export(val packId: String, val target: Uri) : ModsUiIntent

    data class Delete(val packId: String) : ModsUiIntent

    data object Retry : ModsUiIntent
}

sealed interface ModsUiEffect {
    /** A one-off message; [argument] fills the resource's single placeholder when present. */
    data class Message(
        @StringRes val messageRes: Int,
        val argument: String? = null,
    ) : ModsUiEffect
}
