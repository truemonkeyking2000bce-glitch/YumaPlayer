/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 *
 * The mini player and the progress slider. Both take the active mod's playbar style:
 * background, progress colour, track thickness, a GIF thumb and a GIF decoration.
 */
import { useSignal } from "@preact/signals";
import { activeAssets, activeStyle } from "../mods/store";
import { backgroundTone, parseColor } from "../mods/style";
import { buffering, current, durationMs, next, playbackError, playing, positionMs, seek, togglePlay } from "../player/player";
import { Cover, formatTime, IconButton, ModImage } from "./common";
import { ModBackground, useAnimationAllowed } from "./ModBackground";

export function ProgressSlider({ compact = false }: { compact?: boolean }) {
  const spec = activeStyle.value.playbar;
  const animate = useAnimationAllowed();
  const dragging = useSignal<number | null>(null);
  const duration = durationMs.value;
  const value = dragging.value ?? positionMs.value;
  const pct = duration > 0 ? Math.min(100, (value / duration) * 100) : 0;
  const thumb = activeAssets.value(spec.thumbGif);
  const color = parseColor(spec.progressColor);
  const style: Record<string, string> = { "--p": `${pct}%`, "--thick": String(spec.thickness) };
  if (color) style["--progress"] = color;

  return (
    <div class={`progress ${compact ? "is-compact" : ""}`} data-slider={spec.sliderStyle?.toLowerCase() ?? "default"} style={style}>
      <input
        type="range" min={0} max={Math.max(1, duration)} step={250} value={value}
        aria-label="Seek" aria-valuetext={`${formatTime(value)} of ${formatTime(duration)}`}
        disabled={!current.value || duration <= 0}
        tabIndex={compact ? -1 : undefined} aria-hidden={compact || undefined}
        onInput={(e) => { dragging.value = Number((e.target as HTMLInputElement).value); }}
        onChange={(e) => { seek(Number((e.target as HTMLInputElement).value)); dragging.value = null; }}
      />
      {thumb && <ModImage src={thumb} animate={animate.value} class="progress-gif-thumb" fit="contain" />}
      {!compact && (
        <div class="progress-times"><span>{formatTime(value)}</span><span>{formatTime(duration)}</span></div>
      )}
    </div>
  );
}

export function MiniPlayer({ onOpen }: { onOpen: () => void }) {
  const track = current.value;
  const animate = useAnimationAllowed();
  if (!track) return null;
  const spec = activeStyle.value.playbar;
  const decoration = activeAssets.value(spec.decorationGif);
  return (
    <div class="mini-player" data-surface={backgroundTone(spec.background) ?? undefined} role="region" aria-label="Now playing">
      <ModBackground spec={spec.background} />
      <button type="button" class="mini-main" onClick={onOpen} aria-label={`Open player: ${track.title}`}>
        <Cover track={track} size={44} />
        <span class="mini-text">
          <span class="mini-title">{track.title}</span>
          <span class="mini-artist">{playbackError.value ?? track.artist}</span>
        </span>
      </button>
      {decoration && <ModImage src={decoration} animate={animate.value} class="mini-decoration" fit="contain" />}
      <IconButton icon={playing.value ? "pause" : "play"} label={playing.value ? "Pause" : "Play"} onClick={togglePlay} class={buffering.value ? "is-buffering" : ""} />
      <IconButton icon="next" label="Next" onClick={() => void next()} />
      <ProgressSlider compact />
    </div>
  );
}
