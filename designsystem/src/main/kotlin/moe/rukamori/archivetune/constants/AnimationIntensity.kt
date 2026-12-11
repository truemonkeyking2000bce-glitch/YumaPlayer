/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.constants

/**
 * How much motion the UI is allowed to use.
 *
 * Only [SUBTLE] and [FULL] are ever persisted as the user's "motion level". [OFF] is derived from the
 * long-standing "disable animations" preference and from the system "Remove animations" setting, so the
 * existing Graphics toggle and the new selector can never disagree.
 */
enum class AnimationIntensity {
    OFF,
    SUBTLE,
    FULL,
    ;

    val isEnabled: Boolean get() = this != OFF

    companion object {
        /** Persisted levels; [OFF] is intentionally not one of them. */
        val storableLevels: List<AnimationIntensity> = listOf(SUBTLE, FULL)

        fun fromStoredLevel(name: String?): AnimationIntensity =
            storableLevels.firstOrNull { it.name == name } ?: FULL

        /**
         * @param storedLevel the persisted level name (SUBTLE / FULL), or null when never set.
         * @param legacyAnimationsDisabled the existing "disable animations" preference.
         * @param systemAnimationsEnabled false when the OS animator duration scale is 0
         *   (Android's equivalent of `prefers-reduced-motion: reduce`).
         */
        fun resolve(
            storedLevel: String?,
            legacyAnimationsDisabled: Boolean,
            systemAnimationsEnabled: Boolean,
        ): AnimationIntensity =
            when {
                !systemAnimationsEnabled -> OFF
                legacyAnimationsDisabled -> OFF
                else -> fromStoredLevel(storedLevel)
            }
    }
}
