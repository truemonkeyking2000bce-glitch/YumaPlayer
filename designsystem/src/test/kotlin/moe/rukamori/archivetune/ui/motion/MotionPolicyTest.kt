/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.ui.motion

import moe.rukamori.archivetune.constants.AnimationIntensity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionPolicyTest {
    @Test
    fun systemReducedMotion_alwaysWins() {
        assertEquals(
            AnimationIntensity.OFF,
            AnimationIntensity.resolve("FULL", legacyAnimationsDisabled = false, systemAnimationsEnabled = false),
        )
    }

    @Test
    fun legacyDisableToggle_mapsToOff() {
        assertEquals(
            AnimationIntensity.OFF,
            AnimationIntensity.resolve("SUBTLE", legacyAnimationsDisabled = true, systemAnimationsEnabled = true),
        )
    }

    @Test
    fun storedLevel_isUsedWhenAnimationsAllowed() {
        assertEquals(
            AnimationIntensity.SUBTLE,
            AnimationIntensity.resolve("SUBTLE", legacyAnimationsDisabled = false, systemAnimationsEnabled = true),
        )
    }

    @Test
    fun missingOrInvalidLevel_defaultsToFull() {
        assertEquals(AnimationIntensity.FULL, AnimationIntensity.resolve(null, false, true))
        assertEquals(AnimationIntensity.FULL, AnimationIntensity.resolve("OFF", false, true))
        assertEquals(AnimationIntensity.FULL, AnimationIntensity.resolve("garbage", false, true))
    }

    @Test
    fun revealSpec_offHasNoSpec_subtleIsSmallerThanFull() {
        assertNull(RevealSpec.forIntensity(AnimationIntensity.OFF))
        val subtle = RevealSpec.forIntensity(AnimationIntensity.SUBTLE)!!
        val full = RevealSpec.forIntensity(AnimationIntensity.FULL)!!
        assertTrue(subtle.offsetDp < full.offsetDp)
        assertTrue(subtle.durationMillis < full.durationMillis)
    }

    @Test
    fun revealSpec_staggerIsCapped() {
        val spec = RevealSpec.Full
        assertEquals(0L, spec.delayForSlot(0))
        assertEquals(spec.staggerMillis * spec.maxStaggerSlots, spec.delayForSlot(100))
    }

    @Test
    fun claim_animatesEachKeyOnce() {
        val state = ScrollRevealState.create()
        assertEquals(0, state.claim("a", nowNanos = 0L))
        assertEquals(-1, state.claim("a", nowNanos = 1L))
        assertTrue(state.hasRevealed("a"))
    }

    @Test
    fun claim_staggersItemsAppearingTogether_andResetsAfterWindow() {
        val state = ScrollRevealState.create()
        assertEquals(0, state.claim("a", 0L))
        assertEquals(1, state.claim("b", 10_000_000L))
        assertEquals(2, state.claim("c", 20_000_000L))
        val later = 20_000_000L + ScrollRevealState.BURST_WINDOW_NANOS + 1
        assertEquals(0, state.claim("d", later))
    }

    @Test
    fun claim_skipsAnimationWhileFlingingFast_butStillMarksRevealed() {
        val state = ScrollRevealState.create()
        state.setFastScrolling(true)
        assertEquals(-1, state.claim("a", 0L))
        state.setFastScrolling(false)
        assertEquals(-1, state.claim("a", 1L))
        assertEquals(0, state.claim("b", 2L))
    }

    @Test
    fun restoredState_doesNotReplayRevealedItems() {
        val restored = ScrollRevealState.create(listOf("a", "b"))
        assertEquals(-1, restored.claim("a", 0L))
        assertEquals(0, restored.claim("c", 0L))
    }
}
