/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.ui.mods

import androidx.compose.ui.graphics.Color
import moe.rukamori.archivetune.constants.AnimationIntensity
import moe.rukamori.archivetune.ui.component.lyrics.YumaLyricsAlignment
import moe.rukamori.archivetune.ui.component.lyrics.YumaLyricsStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModStyleTest {
    @Test
    fun json_roundTrips() {
        val style =
            ModStyle(
                name = "Neon",
                lyrics =
                    LyricsStyleSpec(
                        presentation = LyricsPresentation.GLOW_PULSE,
                        glowColor = "#FF00E5FF",
                        background = BackgroundSpec(BackgroundType.GIF, asset = "custom/bg.gif", dim = 0.5f),
                    ),
                playbar = PlaybarStyleSpec(thumbGif = "custom/cat.gif", thickness = 1.5f),
            )
        assertEquals(style.sanitized(), ModStyle.fromJsonOrNull(style.toJson()))
    }

    @Test
    fun garbageAndOversizedJson_areRejected() {
        assertNull(ModStyle.fromJsonOrNull(null))
        assertNull(ModStyle.fromJsonOrNull("not json"))
        assertNull(ModStyle.fromJsonOrNull("{\"formatVersion\": 99}"))
        assertNull(ModStyle.fromJsonOrNull("{\"name\":\"" + "x".repeat(70_000) + "\"}"))
    }

    @Test
    fun unknownKeysAndEnumValues_fallBackToDefaults() {
        val style = ModStyle.fromJsonOrNull("""{"lyrics":{"presentation":"hologram","futureKey":1},"extra":true}""")!!
        assertEquals(LyricsPresentation.CLASSIC, style.lyrics.presentation)
    }

    @Test
    fun outOfRangeNumbers_areClamped() {
        val spec =
            LyricsStyleSpec(
                sizeScale = 50f,
                weight = 1234,
                glowStrength = -3f,
                animationSpeed = Float.NaN,
                inactiveAlpha = 7f,
                lineSpacing = 0.1f,
            ).sanitized()
        assertEquals(1.6f, spec.sizeScale)
        assertEquals(900, spec.weight)
        assertEquals(0f, spec.glowStrength)
        assertEquals(1f, spec.animationSpeed)
        assertEquals(1f, spec.inactiveAlpha)
        assertEquals(1f, spec.lineSpacing)
    }

    @Test
    fun assetRefs_rejectTraversalAbsoluteAndBadExtensions() {
        assertTrue(ModAssetRef.isValid("custom/bg.gif"))
        assertTrue(ModAssetRef.isValid("packs/neon-pack/assets/font.ttf", ModAssetRef.FONT_EXTENSIONS))
        assertFalse(ModAssetRef.isValid("../secret.gif"))
        assertFalse(ModAssetRef.isValid("custom/../../x.gif"))
        assertFalse(ModAssetRef.isValid("/data/data/app/x.gif"))
        assertFalse(ModAssetRef.isValid("custom/.hidden.gif"))
        assertFalse(ModAssetRef.isValid("C:/x.gif"))
        assertFalse(ModAssetRef.isValid("custom\\x.gif"))
        assertFalse(ModAssetRef.isValid("custom/script.js"))
        assertFalse(ModAssetRef.isValid("custom/font.ttf", ModAssetRef.GIF_EXTENSIONS))
    }

    @Test
    fun invalidBackgrounds_collapseToNone() {
        assertTrue(BackgroundSpec(BackgroundType.GIF, asset = "../evil.gif").sanitized().isNone)
        assertTrue(BackgroundSpec(BackgroundType.GRADIENT, colors = listOf("#FF0000")).sanitized().isNone)
        assertTrue(BackgroundSpec(BackgroundType.SOLID, colors = listOf("red")).sanitized().isNone)
        val ok = BackgroundSpec(BackgroundType.GRADIENT, colors = listOf("#FF0000", "#00FF00", "#0000FF", "#FFFFFF", "#000000")).sanitized()
        assertEquals(BackgroundSpec.MAX_COLORS, ok.colors.size)
    }

    @Test
    fun fontAsset_withoutValidRef_fallsBackToAppFont() {
        assertEquals(FontSpec(), FontSpec(FontSource.ASSET, "custom/x.gif").sanitized())
        assertEquals(FontSpec(FontSource.ASSET, "custom/x.ttf"), FontSpec(FontSource.ASSET, "custom/x.ttf").sanitized())
    }

    @Test
    fun colors_parseOnlyHex() {
        assertEquals(Color(0xFFFF0000), ModColors.parse("#FF0000"))
        assertEquals(Color(0x80FF0000), ModColors.parse("#80FF0000"))
        assertNull(ModColors.parse("#F00"))
        assertNull(ModColors.parse("blue"))
        assertEquals("#80FF0000", ModColors.format(Color(0x80FF0000)))
    }

    @Test
    fun mapAssets_rewritesEveryRef() {
        val style =
            ModStyle(
                lyrics = LyricsStyleSpec(font = FontSpec(FontSource.ASSET, "custom/a.ttf"), background = BackgroundSpec(BackgroundType.IMAGE, asset = "custom/b.png")),
                playbar = PlaybarStyleSpec(thumbGif = "custom/c.gif", decorationGif = "custom/d.gif"),
            )
        val rewritten = style.mapAssets { "assets/" + it.substringAfterLast('/') }
        assertEquals(listOf("assets/a.ttf", "assets/b.png", "assets/c.gif", "assets/d.gif"), rewritten.assetRefs())
    }

    @Test
    fun focus_hidesOtherLines_andCentres() {
        val out = LyricsStyleSpec(presentation = LyricsPresentation.FOCUS).applyTo(YumaLyricsStyle(), AnimationIntensity.FULL)
        assertEquals(YumaLyricsAlignment.Center, out.alignment)
        assertTrue(out.tokens.visual.past.all { it.alpha == 0f })
        assertTrue(out.tokens.visual.upcoming.all { it.alpha == 0f })
        assertFalse(out.blurEnabled)
    }

    @Test
    fun typewriter_hidesUnsungWords() {
        val out = LyricsStyleSpec(presentation = LyricsPresentation.TYPEWRITER).applyTo(YumaLyricsStyle(), AnimationIntensity.FULL)
        assertTrue(out.tokens.visual.dimAlpha < 0.1f)
    }

    @Test
    fun minimal_hasNoGlowNoWaveNoBlur() {
        val out = LyricsStyleSpec(presentation = LyricsPresentation.MINIMAL).applyTo(YumaLyricsStyle(), AnimationIntensity.FULL)
        assertEquals(0f, out.tokens.visual.glowAlpha)
        assertFalse(out.tokens.motion.letterWave.enabled)
        assertFalse(out.tokens.motion.wobble.enabled)
        assertFalse(out.blurEnabled)
    }

    @Test
    fun motionOff_disablesEveryMotionToken_evenForGlowPulse() {
        val out = LyricsStyleSpec(presentation = LyricsPresentation.GLOW_PULSE).applyTo(YumaLyricsStyle(), AnimationIntensity.OFF)
        assertFalse(out.tokens.motion.letterWave.enabled)
        assertFalse(out.tokens.motion.wobble.enabled)
        assertNull(out.tokens.motion.wordBounce)
    }

    @Test
    fun motionSubtle_reducesAmplitude() {
        val full = LyricsStyleSpec(presentation = LyricsPresentation.GLOW_PULSE).applyTo(YumaLyricsStyle(), AnimationIntensity.FULL)
        val subtle = LyricsStyleSpec(presentation = LyricsPresentation.GLOW_PULSE).applyTo(YumaLyricsStyle(), AnimationIntensity.SUBTLE)
        assertTrue(subtle.tokens.motion.wobble.peakTranslateEm < full.tokens.motion.wobble.peakTranslateEm)
        assertTrue(subtle.tokens.motion.wordBounce!!.liftEm < full.tokens.motion.wordBounce!!.liftEm)
    }

    @Test
    fun speed_scalesDurations() {
        val fast = LyricsStyleSpec(animationSpeed = 2f).applyTo(YumaLyricsStyle(), AnimationIntensity.FULL)
        val base = YumaLyricsStyle()
        assertEquals(base.tokens.motion.scrollBaseSecs / 2f, fast.tokens.motion.scrollBaseSecs, 1e-4f)
        // Sync offsets must not change with speed.
        assertEquals(base.tokens.timing.lineOffsetMs, fast.tokens.timing.lineOffsetMs)
    }

    @Test
    fun colours_andGlow_areApplied_defaultsKeepBase() {
        val base = YumaLyricsStyle(textColor = Color.White)
        val untouched = LyricsStyleSpec().applyTo(base, AnimationIntensity.FULL)
        assertEquals(Color.White, untouched.textColor)
        assertNull(untouched.glowColor)
        val tinted = LyricsStyleSpec(activeColor = "#FFFFD700", glowColor = "#FF00E5FF", glowStrength = 0f).applyTo(base, AnimationIntensity.FULL)
        assertEquals(Color(0xFFFFD700), tinted.textColor)
        assertEquals(Color(0xFF00E5FF), tinted.glowColor)
        assertEquals(0f, tinted.tokens.visual.glowAlpha)
    }
}
