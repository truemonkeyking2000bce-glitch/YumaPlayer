/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.ui.screens.settings.customize.studio

import androidx.compose.runtime.Immutable
import androidx.annotation.StringRes
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import moe.rukamori.archivetune.R
import moe.rukamori.archivetune.mods.ModAssetKind
import moe.rukamori.archivetune.ui.mods.BackgroundType
import moe.rukamori.archivetune.ui.mods.FontSource
import moe.rukamori.archivetune.ui.mods.FontSpec
import moe.rukamori.archivetune.ui.mods.ModStyle

/** Which slot a picked file goes into. */
enum class StudioAssetTarget(val kind: ModAssetKind) {
    FONT(ModAssetKind.FONT),
    LYRICS_IMAGE(ModAssetKind.IMAGE),
    LYRICS_GIF(ModAssetKind.GIF),
    PLAYBAR_IMAGE(ModAssetKind.IMAGE),
    PLAYBAR_GIF(ModAssetKind.GIF),
    THUMB(ModAssetKind.GIF),
    DECORATION(ModAssetKind.GIF),
}

internal enum class StudioTab(val labelRes: Int) {
    PRESETS(R.string.style_tab_presets),
    LYRICS(R.string.style_tab_lyrics),
    COLORS(R.string.style_tab_colors),
    MOTION(R.string.style_tab_motion),
    BACKGROUND(R.string.style_tab_background),
    PLAYBAR(R.string.style_tab_playbar),
}

/** Puts an imported asset into the slot it was picked for, switching that slot's type if needed. */
internal fun ModStyle.withAsset(
    target: StudioAssetTarget,
    ref: String,
): ModStyle =
    when (target) {
        StudioAssetTarget.FONT ->
            copy(lyrics = lyrics.copy(font = FontSpec(FontSource.ASSET, ref)))
        StudioAssetTarget.LYRICS_IMAGE ->
            copy(lyrics = lyrics.copy(background = lyrics.background.copy(type = BackgroundType.IMAGE, asset = ref, colors = emptyList())))
        StudioAssetTarget.LYRICS_GIF ->
            copy(lyrics = lyrics.copy(background = lyrics.background.copy(type = BackgroundType.GIF, asset = ref, colors = emptyList())))
        StudioAssetTarget.PLAYBAR_IMAGE ->
            copy(playbar = playbar.copy(background = playbar.background.copy(type = BackgroundType.IMAGE, asset = ref, colors = emptyList())))
        StudioAssetTarget.PLAYBAR_GIF ->
            copy(playbar = playbar.copy(background = playbar.background.copy(type = BackgroundType.GIF, asset = ref, colors = emptyList())))
        StudioAssetTarget.THUMB -> copy(playbar = playbar.copy(thumbGif = ref))
        StudioAssetTarget.DECORATION -> copy(playbar = playbar.copy(decorationGif = ref))
    }.sanitized()

@Immutable
data class StyleStudioUiState(
    /** The style being edited; it only takes effect on [StyleStudioUiIntent.Apply]. */
    val draft: ModStyle = ModStyle.Default,
    val presets: List<ModStyle> = emptyList(),
    /** Name of the applied style, or null when mods are off. */
    val activeStyleName: String? = null,
    val isBusy: Boolean = false,
)

sealed interface StyleStudioUiIntent {
    data class EditDraft(val style: ModStyle) : StyleStudioUiIntent

    data class AssetPicked(val target: StudioAssetTarget, val source: Uri) : StyleStudioUiIntent

    data class SavePreset(val name: String) : StyleStudioUiIntent

    data class DeletePreset(val name: String) : StyleStudioUiIntent

    data object Apply : StyleStudioUiIntent

    data object TurnOff : StyleStudioUiIntent

    data class Export(val target: Uri) : StyleStudioUiIntent

    data class Import(val source: Uri) : StyleStudioUiIntent
}

sealed interface StyleStudioUiEffect {
    /** A one-off message; [argument] fills the resource's single placeholder when present. */
    data class Message(
        @StringRes val messageRes: Int,
        val argument: String? = null,
    ) : StyleStudioUiEffect
}
