/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.ui.screens.settings.customize.mods

import androidx.annotation.StringRes
import moe.rukamori.archivetune.R
import moe.rukamori.archivetune.mods.ModError
import moe.rukamori.archivetune.mods.ModException

/** The message shown for a typed mod failure. Structural pack problems share one "not a valid pack" text. */
@StringRes
fun ModError.messageRes(): Int =
    when (this) {
        ModError.FILE_TOO_LARGE -> R.string.mods_error_file_too_large
        ModError.UNSUPPORTED_FILE_TYPE -> R.string.mods_error_unsupported_type
        ModError.IMAGE_INVALID -> R.string.mods_error_image_invalid
        ModError.PACK_TOO_LARGE -> R.string.mods_error_pack_too_large
        ModError.PACK_TOO_MANY_FILES -> R.string.mods_error_pack_too_many_files
        ModError.PACK_UNSAFE_PATH,
        ModError.PACK_DUPLICATE_FILES,
        ModError.PACK_NO_MANIFEST,
        ModError.PACK_BAD_MANIFEST,
        ModError.PACK_NO_STYLE,
        ModError.PACK_BAD_STYLE,
        ModError.PACK_BAD_ID,
        -> R.string.mods_error_invalid_pack
        ModError.PACK_NEEDS_NEWER_APP -> R.string.mods_error_needs_newer_app
        ModError.TOO_MANY_PACKS -> R.string.mods_error_too_many_packs
        ModError.PACK_NOT_INSTALLED -> R.string.mods_error_not_installed
        ModError.PACK_DAMAGED -> R.string.mods_error_damaged
        ModError.CANNOT_READ -> R.string.mods_error_cannot_read
        ModError.CANNOT_WRITE -> R.string.mods_error_cannot_write
    }

@StringRes
fun Throwable.modErrorMessageRes(): Int = (this as? ModException)?.error?.messageRes() ?: R.string.mods_error_unknown
