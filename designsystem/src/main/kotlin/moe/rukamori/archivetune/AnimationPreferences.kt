/*
 * YumaPlayer (2026) | Modified work by MuwMix
 * ArchiveTune (2026) | Original work by © Rukamori
 * GPL-3.0 License | Contributors: see git history
 */

package moe.rukamori.archivetune

import androidx.compose.runtime.compositionLocalOf
import moe.rukamori.archivetune.constants.AnimationIntensity

val LocalAnimationsDisabled = compositionLocalOf { false }

/** Resolved motion level (system setting + user preference). OFF implies [LocalAnimationsDisabled]. */
val LocalAnimationIntensity = compositionLocalOf { AnimationIntensity.FULL }
val LocalMarqueeEnabled = compositionLocalOf { true }
val LocalBlurDisabled = compositionLocalOf { false }
