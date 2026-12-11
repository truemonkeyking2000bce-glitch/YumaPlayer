/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.ui.mods

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import moe.rukamori.archivetune.constants.AnimationIntensity
import moe.rukamori.archivetune.ui.component.lyrics.LineDistanceStyle
import moe.rukamori.archivetune.ui.component.lyrics.WordBounceTokens
import moe.rukamori.archivetune.ui.component.lyrics.YumaLyricsAlignment
import moe.rukamori.archivetune.ui.component.lyrics.YumaLyricsStyle
import moe.rukamori.archivetune.ui.component.lyrics.YumaLyricsTokens

/** Amplitude multiplier used for "Subtle" motion. */
internal const val SUBTLE_AMPLITUDE = 0.4f

/**
 * Applies a lyrics style spec on top of the style the app built from the user's own settings.
 *
 * Order: presentation preset → user-facing knobs (colours, glow, blur, speed) → motion level cap.
 * The motion level always wins, so Off never animates and Subtle never exceeds ~40% amplitude.
 *
 * @param fontFamily the resolved family for [LyricsStyleSpec.font], or null to keep the base font.
 */
fun LyricsStyleSpec.applyTo(
    base: YumaLyricsStyle,
    intensity: AnimationIntensity,
    fontFamily: FontFamily? = null,
): YumaLyricsStyle {
    val spec = sanitized()
    var tokens = presentationTokens(spec.presentation, base.tokens)

    val visual = tokens.visual
    val glow = spec.glowStrength
    tokens =
        tokens.copy(
            visual =
                visual.copy(
                    glowAlpha = (visual.glowAlpha * glow).coerceIn(0f, 1f),
                    longGlowAlpha = (visual.longGlowAlpha * glow).coerceIn(0f, 1f),
                    glowRemRatio = visual.glowRemRatio * (0.5f + 0.5f * glow),
                    dimAlpha = spec.inactiveAlpha ?: visual.dimAlpha,
                ),
        )
    tokens = tokens.withSpeed(spec.animationSpeed)
    tokens = tokens.withIntensity(intensity)

    val presentationForcesNoBlur = spec.presentation == LyricsPresentation.MINIMAL || spec.presentation == LyricsPresentation.FOCUS
    val blurEnabled = !presentationForcesNoBlur && (spec.blur ?: base.blurEnabled)
    val focusScale = if (spec.presentation == LyricsPresentation.FOCUS) 1.2f else 1f

    return base.copy(
        textScale = (base.textScale * spec.sizeScale * focusScale).coerceIn(0.5f, 2.2f),
        alignment =
            when {
                spec.presentation == LyricsPresentation.FOCUS && spec.align == LyricsAlign.AUTO -> YumaLyricsAlignment.Center
                spec.align == LyricsAlign.START -> YumaLyricsAlignment.Start
                spec.align == LyricsAlign.CENTER -> YumaLyricsAlignment.Center
                spec.align == LyricsAlign.END -> YumaLyricsAlignment.End
                else -> base.alignment
            },
        blurEnabled = blurEnabled,
        maxBlurRadiusDp = base.maxBlurRadiusDp * spec.blurStrength,
        textColor = ModColors.parse(spec.activeColor) ?: base.textColor,
        inactiveColor = ModColors.parse(spec.inactiveColor) ?: base.inactiveColor,
        glowColor = ModColors.parse(spec.glowColor) ?: base.glowColor,
        fontFamily = fontFamily ?: base.fontFamily,
        fontWeight = FontWeight(spec.weight),
        lineSpacingMultiplier = spec.lineSpacing ?: base.lineSpacingMultiplier,
        tokens = tokens,
    )
}

/** Token preset for each presentation, derived from the app's current tokens. */
internal fun presentationTokens(
    presentation: LyricsPresentation,
    base: YumaLyricsTokens,
): YumaLyricsTokens {
    val motion = base.motion
    val visual = base.visual
    return when (presentation) {
        LyricsPresentation.CLASSIC -> base

        LyricsPresentation.KARAOKE ->
            base.copy(
                motion =
                    motion.copy(
                        letterWave = motion.letterWave.copy(enabled = false),
                        wobble = motion.wobble.copy(enabled = false),
                        restScale = 1f,
                    ),
                visual = visual.copy(dimAlpha = 0.45f, glowAlpha = 0.75f, longGlowAlpha = 0.75f),
            )

        LyricsPresentation.FOCUS -> {
            val hidden = listOf(LineDistanceStyle(alpha = 0f, blurFraction = 0f))
            base.copy(
                motion = motion.copy(restScale = 0.9f),
                visual = visual.copy(anchorRatio = 0.42f, past = hidden, upcoming = hidden),
            )
        }

        LyricsPresentation.TYPEWRITER ->
            base.copy(
                motion =
                    motion.copy(
                        letterWave = motion.letterWave.copy(enabled = false),
                        wobble = motion.wobble.copy(enabled = false),
                        wordBounce = WordBounceTokens(liftEm = 0.12f, scale = 1.04f, secs = 0.3f, spring = true),
                        restScale = 1f,
                    ),
                visual = visual.copy(dimAlpha = 0.04f),
            )

        LyricsPresentation.GLOW_PULSE ->
            base.copy(
                motion =
                    motion.copy(
                        wobble = motion.wobble.copy(enabled = true, peakTranslateEm = 0.08f, peakScaleX = 1.04f),
                        wordBounce = WordBounceTokens(liftEm = 0.06f, scale = 1.06f, secs = 0.4f, spring = true),
                    ),
                visual = visual.copy(glowAlpha = 1f, longGlowAlpha = 1f, glowRemRatio = visual.glowRemRatio * 1.6f),
            )

        LyricsPresentation.MINIMAL ->
            base.copy(
                motion =
                    motion.copy(
                        letterWave = motion.letterWave.copy(enabled = false),
                        wobble = motion.wobble.copy(enabled = false),
                        wordBounce = null,
                        restScale = 1f,
                    ),
                visual = visual.copy(glowAlpha = 0f, longGlowAlpha = 0f),
            )
    }
}

/** Scales every animation duration by 1/[speed]; timing offsets that keep lyrics in sync are untouched. */
internal fun YumaLyricsTokens.withSpeed(speed: Float): YumaLyricsTokens {
    if (speed == 1f) return this
    val k = 1f / speed
    val m = motion
    return copy(
        motion =
            m.copy(
                scaleSecs = m.scaleSecs * k,
                opacityTransitionSecs = m.opacityTransitionSecs * k,
                blurTransitionSecs = m.blurTransitionSecs * k,
                scrollBaseSecs = m.scrollBaseSecs * k,
                letterWave = m.letterWave.copy(secs = m.letterWave.secs * k, longWordSecs = m.letterWave.longWordSecs * k),
                wobble = m.wobble.copy(secs = m.wobble.secs * k),
                wordBounce = m.wordBounce?.let { it.copy(secs = it.secs * k) },
            ),
        timing =
            timing.copy(
                lineFadeSec = timing.lineFadeSec * k,
                exitFadeSec = timing.exitFadeSec * k,
                decoEntrySec = timing.decoEntrySec * k,
            ),
    )
}

/** Caps motion to the user's Off/Subtle/Full setting. */
internal fun YumaLyricsTokens.withIntensity(intensity: AnimationIntensity): YumaLyricsTokens {
    val m = motion
    return when (intensity) {
        AnimationIntensity.FULL -> this
        AnimationIntensity.SUBTLE ->
            copy(
                motion =
                    m.copy(
                        letterWave =
                            m.letterWave.copy(
                                crestEm = m.letterWave.crestEm * SUBTLE_AMPLITUDE,
                                settleEm = m.letterWave.settleEm * SUBTLE_AMPLITUDE,
                                emphasis = 1f + (m.letterWave.emphasis - 1f) * SUBTLE_AMPLITUDE,
                            ),
                        wobble =
                            m.wobble.copy(
                                peakTranslateEm = m.wobble.peakTranslateEm * SUBTLE_AMPLITUDE,
                                peakScaleX = 1f + (m.wobble.peakScaleX - 1f) * SUBTLE_AMPLITUDE,
                            ),
                        wordBounce =
                            m.wordBounce?.let {
                                it.copy(liftEm = it.liftEm * SUBTLE_AMPLITUDE, scale = 1f + (it.scale - 1f) * SUBTLE_AMPLITUDE, spring = false)
                            },
                    ),
            )
        AnimationIntensity.OFF ->
            copy(
                motion =
                    m.copy(
                        letterWave = m.letterWave.copy(enabled = false),
                        wobble = m.wobble.copy(enabled = false),
                        wordBounce = null,
                    ),
            )
    }
}

/** Resolves a spec background's colours (null when the spec has none). */
fun BackgroundSpec.parsedColors(): List<Color> = colors.mapNotNull(ModColors::parse)
