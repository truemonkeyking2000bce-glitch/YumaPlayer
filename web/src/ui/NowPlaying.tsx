/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */
import { useEffect, useState } from "preact/hooks";
import { parseLrc, type Lyrics as LyricsData } from "../lib/lrc";
import { fetchLyrics } from "../lib/lrclib";
import type { Track } from "../lib/library";
import { activeStyle } from "../mods/store";
import { backgroundTone } from "../mods/style";
import { current, cycleRepeat, next, playing, previous, repeat, shuffle, togglePlay } from "../player/player";
import { Cover, IconButton } from "./common";
import { Lyrics } from "./Lyrics";
import { ModBackground } from "./ModBackground";
import { ProgressSlider } from "./Playbar";

type LyricsStatus = "idle" | "loading" | "missing" | "error" | "ready";

/** Lyrics for a track: an .lrc imported with it first, then LRCLIB. */
function useLyrics(track: Track | null): { lyrics: LyricsData | null; status: LyricsStatus } {
  const [state, setState] = useState<{ id: string | null; lyrics: LyricsData | null; status: LyricsStatus }>({ id: null, lyrics: null, status: "idle" });
  useEffect(() => {
    if (!track) { setState({ id: null, lyrics: null, status: "idle" }); return; }
    if (track.localLrc) { setState({ id: track.id, lyrics: parseLrc(track.localLrc), status: "ready" }); return; }
    const controller = new AbortController();
    setState({ id: track.id, lyrics: null, status: "loading" });
    fetchLyrics({ title: track.title, artist: track.artist, album: track.album, durationSec: track.durationSec }, controller.signal)
      .then((lyrics) => setState({ id: track.id, lyrics, status: lyrics ? "ready" : "missing" }))
      .catch((e) => { if (!controller.signal.aborted) { console.warn("Lyrics lookup failed", e); setState({ id: track.id, lyrics: null, status: "error" }); } });
    return () => controller.abort();
  }, [track?.id]);
  return state.id === (track?.id ?? null) ? state : { lyrics: null, status: track ? "loading" : "idle" };
}

export function NowPlaying({ open, onClose }: { open: boolean; onClose: () => void }) {
  const track = current.value;
  const [showLyrics, setShowLyrics] = useState(true);
  // Only fetch and animate lyrics while the sheet is open.
  const { lyrics, status } = useLyrics(open ? track : null);

  useEffect(() => {
    if (!open) return;
    const onKey = (e: KeyboardEvent) => { if (e.key === "Escape") onClose(); };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [open]);

  return (
    <section class={`now-playing ${open ? "is-open" : ""}`} data-surface={backgroundTone(activeStyle.value.lyrics.background) ?? undefined} aria-hidden={!open} aria-label="Player" inert={!open}>
      {open && <ModBackground spec={activeStyle.value.lyrics.background} />}
      <header class="np-header">
        <IconButton icon="down" label="Close player" onClick={onClose} />
        <span class="np-caption">Now playing</span>
        <IconButton icon="lyrics" label={showLyrics ? "Hide lyrics" : "Show lyrics"} active={showLyrics} onClick={() => setShowLyrics(!showLyrics)} />
      </header>
      <div class={`np-body ${showLyrics ? "with-lyrics" : ""}`}>
        <div class="np-art">
          <Cover track={track} class="np-cover" />
          <div class="np-meta">
            <h2>{track?.title ?? "Nothing playing"}</h2>
            <p>{track ? [track.artist, track.album].filter(Boolean).join(" · ") : ""}</p>
          </div>
          <ProgressSlider />
          <div class="np-controls">
            <IconButton icon="shuffle" label="Shuffle" active={shuffle.value} onClick={() => { shuffle.value = !shuffle.value; }} size={22} />
            <IconButton icon="prev" label="Previous" onClick={() => void previous()} size={32} />
            <IconButton icon={playing.value ? "pause" : "play"} label={playing.value ? "Pause" : "Play"} onClick={togglePlay} size={36} class="np-play" />
            <IconButton icon="next" label="Next" onClick={() => void next()} size={32} />
            <IconButton icon={repeat.value === "one" ? "repeatOne" : "repeat"} label={`Repeat: ${repeat.value}`} active={repeat.value !== "off"} onClick={cycleRepeat} size={22} />
          </div>
        </div>
        {showLyrics && open && <Lyrics lyrics={lyrics} status={status} />}
      </div>
    </section>
  );
}
