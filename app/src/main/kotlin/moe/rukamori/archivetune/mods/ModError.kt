/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.mods

/** Why a mod file was rejected or an operation failed. The UI maps each cause to a localized message. */
enum class ModError {
    FILE_TOO_LARGE,
    UNSUPPORTED_FILE_TYPE,
    IMAGE_INVALID,
    PACK_TOO_LARGE,
    PACK_TOO_MANY_FILES,
    PACK_UNSAFE_PATH,
    PACK_DUPLICATE_FILES,
    PACK_NO_MANIFEST,
    PACK_BAD_MANIFEST,
    PACK_NO_STYLE,
    PACK_BAD_STYLE,
    PACK_BAD_ID,
    PACK_NEEDS_NEWER_APP,
    TOO_MANY_PACKS,
    PACK_NOT_INSTALLED,
    PACK_DAMAGED,
    CANNOT_READ,
    CANNOT_WRITE,
}

/** A typed mod failure. Anything else thrown by mod code is unexpected and reported as-is. */
class ModException(val error: ModError) : Exception(error.name)
