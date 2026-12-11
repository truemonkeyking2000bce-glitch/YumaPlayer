/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.ui.screens.settings.customize.studio

import moe.rukamori.archivetune.ui.component.lyrics.YumaLyricsWord
import moe.rukamori.archivetune.ui.component.lyrics.YumaLyricsLine
import moe.rukamori.archivetune.ui.component.lyrics.YumaLyricsDocument
import moe.rukamori.archivetune.ui.settings.SettingsDimensions
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import moe.rukamori.archivetune.LocalAnimationIntensity
import moe.rukamori.archivetune.R
import moe.rukamori.archivetune.mods.LocalActiveModStyle
import moe.rukamori.archivetune.mods.ModBackground
import moe.rukamori.archivetune.mods.ModImage
import moe.rukamori.archivetune.mods.rememberModFontFamily
import moe.rukamori.archivetune.ui.component.lyrics.YumaKaraokeView
import moe.rukamori.archivetune.ui.component.lyrics.YumaLyricsStyle
import moe.rukamori.archivetune.ui.mods.ModStyle
import moe.rukamori.archivetune.ui.mods.applyTo
import moe.rukamori.archivetune.ui.player.player_0.PlayerProgressSlider
import moe.rukamori.archivetune.ui.theme.rememberArchiveTuneLyricsFontFamily


private const val PreviewTextScale = 0.78f
private val PreviewLyricsHeight = 230.dp
private val PreviewBarHeight = 56.dp
private val PreviewArtSize = 38.dp
private val PreviewDecorationSize = 30.dp
private val PreviewIconSize = 26.dp

/**
 * Live preview: the real lyrics engine on a looping demo song, plus a mini playbar and progress slider,
 * all rendered from the draft. The clock only runs while this screen is composed.
 */
@Composable
internal fun StylePreview(
    draft: ModStyle,
    modifier: Modifier = Modifier,
) {
    val intensity = LocalAnimationIntensity.current
    val previewTextColor = MaterialTheme.colorScheme.onSurface
    val baseFont = rememberArchiveTuneLyricsFontFamily()
    val modFont = rememberModFontFamily(draft.lyrics.font)
    val lyricsStyle =
        remember(draft, intensity, baseFont, modFont, previewTextColor) {
            draft.lyrics.applyTo(
                YumaLyricsStyle(textColor = previewTextColor, fontFamily = baseFont, textScale = PreviewTextScale),
                intensity,
                modFont,
            )
        }
    var positionMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        val start = withFrameMillis { it }
        while (true) {
            withFrameMillis { now -> positionMs = (now - start) % DemoLyrics.LOOP_MS }
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(PreviewLyricsHeight)
                    .clip(RoundedCornerShape(SettingsDimensions.RadiusXL))
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest),
        ) {
            ModBackground(spec = draft.lyrics.background, modifier = Modifier.fillMaxSize())
            YumaKaraokeView(
                document = DemoLyrics.document,
                positionMsProvider = { positionMs },
                style = lyricsStyle,
                autoScrollEnabled = true,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Spacer(Modifier.height(SettingsDimensions.RowVerticalPadding))
        // The slider and mini bar read the style from the composition local, so the preview overrides it.
        CompositionLocalProvider(LocalActiveModStyle provides draft) {
            PreviewPlaybar(draft = draft, progress = { (positionMs.toFloat() / DemoLyrics.LOOP_MS).coerceIn(0f, 1f) })
        }
    }
}

@Composable
private fun PreviewPlaybar(
    draft: ModStyle,
    progress: () -> Float,
) {
    Column {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(PreviewBarHeight)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            ModBackground(spec = draft.playbar.background, modifier = Modifier.fillMaxSize())
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxSize().padding(horizontal = SettingsDimensions.RowVerticalPadding),
            ) {
                Box(Modifier.size(PreviewArtSize).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer))
                Column(modifier = Modifier.weight(1f).padding(horizontal = SettingsDimensions.SpaceM)) {
                    Text(stringResource(R.string.style_studio_preview_song), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                    Text(stringResource(R.string.style_studio_preview_artist), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                }
                draft.playbar.decorationGif?.let { ModImage(ref = it, contentScale = ContentScale.Fit, modifier = Modifier.size(PreviewDecorationSize)) }
                Spacer(Modifier.width(SettingsDimensions.SpaceS))
                Icon(painterResource(R.drawable.play), contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(PreviewIconSize))
            }
        }
        PlayerProgressSlider(
            // Constant value: the fill is drawn from progressFractionProvider, so the preview clock never
            // recomposes this subtree.
            value = 0f,
            valueRange = 0f..1f,
            onValueChange = {},
            onValueChangeStarted = {},
            onValueChangeFinished = {},
            accentColor = MaterialTheme.colorScheme.primary,
            progressFractionProvider = progress,
            trackKey = "style_studio_preview",
            markerMs = null,
            durationMs = DemoLyrics.LOOP_MS,
            maxRange = DemoLyrics.LOOP_MS.toFloat(),
            enabled = false,
        )
    }
}

/** An original, word-timed demo verse used only by the preview. */
internal object DemoLyrics {
    private val verse =
        listOf(
            "City lights are humming low",
            "Every street a silver glow",
            "Hold the beat and let it go",
            "We were never moving slow",
            "Sing it back and say hello",
            "Till the morning starts to show",
        )
    private const val LINE_MS = 3_200L
    private const val GAP_MS = 250L
    const val LOOP_MS: Long = (LINE_MS + GAP_MS) * 6 + 1_000L

    val document: YumaLyricsDocument =
        YumaLyricsDocument(
            lines =
                verse.mapIndexed { index, text ->
                    val start = 600L + index * (LINE_MS + GAP_MS)
                    val words = text.split(' ')
                    val step = LINE_MS / words.size
                    YumaLyricsLine(
                        timeMs = start,
                        endTimeMs = start + LINE_MS,
                        text = text,
                        words =
                            words.mapIndexed { w, word ->
                                YumaLyricsWord(
                                    text = if (w < words.lastIndex) "$word " else word,
                                    startMs = start + w * step,
                                    endMs = start + (w + 1) * step,
                                )
                            },
                    )
                },
            isWordSynced = true,
        )
}
