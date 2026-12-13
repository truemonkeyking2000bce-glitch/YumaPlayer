/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 *
 * Synced lyrics. Lines render once; a requestAnimationFrame loop (only while playing and
 * visible) moves the active line and word fill by touching classes and one CSS variable,
 * so nothing re-renders per frame. Speed only changes animation timing, never sync.
 */
import { useSignalEffect } from "@preact/signals";
import { useEffect, useMemo, useRef } from "preact/hooks";
import { activeLineIndex, wordsFor, type Lyrics as LyricsData } from "../lib/lrc";
import { activeFontFamily, activeStyle } from "../mods/store";
import { parseColor, type LyricsPresentation, type LyricsStyleSpec } from "../mods/style";
import { audioTimeMs, playing, positionMs, seek } from "../player/player";
import { blurInactiveLyrics, effectiveMotion, isLowEndDevice } from "../state/settings";

const DEFAULT_INACTIVE_ALPHA: Record<LyricsPresentation, number> = {
  classic: 0.35, karaoke: 0.45, focus: 0, typewriter: 0.35, glow_pulse: 0.35, minimal: 0.45,
};
const FONT_STACKS = { app: "var(--font-ui)", sans: "system-ui, sans-serif", serif: "ui-serif, Georgia, serif", mono: "ui-monospace, Menlo, monospace" };
/** After the user scrolls the lyrics, wait this long before following the song again. */
const USER_SCROLL_HOLD_MS = 3000;

function cssVars(spec: LyricsStyleSpec, fontFamily: string | null): Record<string, string> {
  const vars: Record<string, string> = {
    "--ly-scale": String(spec.sizeScale),
    "--ly-weight": String(spec.weight),
    "--ly-line-height": String(spec.lineSpacing ?? 1.333),
    "--ly-speed": String(spec.animationSpeed),
    "--ly-glow": String(spec.glowStrength),
    "--ly-blur": String(spec.blurStrength),
    "--ly-inactive-alpha": String(spec.inactiveAlpha ?? DEFAULT_INACTIVE_ALPHA[spec.presentation]),
    "--ly-font": fontFamily ? `"${fontFamily}", var(--font-ui)` : FONT_STACKS[spec.font.source === "asset" ? "app" : spec.font.source],
    "--ly-align": spec.align === "auto" ? "start" : spec.align,
  };
  const active = parseColor(spec.activeColor), inactive = parseColor(spec.inactiveColor), glow = parseColor(spec.glowColor);
  if (active) vars["--ly-active"] = active;
  if (inactive) vars["--ly-inactive"] = inactive;
  if (glow) vars["--ly-glow-color"] = glow;
  return vars;
}

export function Lyrics({ lyrics, status }: { lyrics: LyricsData | null; status: "idle" | "loading" | "missing" | "error" | "ready" }) {
  const root = useRef<HTMLDivElement>(null);
  const style = activeStyle.value.lyrics;
  const words = useMemo(() => lyrics?.lines.map(wordsFor) ?? [], [lyrics]);
  const blur = (style.blur ?? blurInactiveLyrics.value) && effectiveMotion.value === "full" && !isLowEndDevice;

  useEffect(() => {
    const el = root.current;
    if (!el || !lyrics?.synced) return;
    const lineEls = [...el.querySelectorAll<HTMLElement>(".ly-line")];
    let active = -2, word = -1, raf = 0, holdUntil = 0;
    const onUserScroll = () => { holdUntil = performance.now() + USER_SCROLL_HOLD_MS; };
    el.addEventListener("wheel", onUserScroll, { passive: true });
    el.addEventListener("touchmove", onUserScroll, { passive: true });

    const centre = (i: number, smooth: boolean) => {
      const line = lineEls[i];
      if (!line || performance.now() < holdUntil) return;
      const top = line.offsetTop - el.clientHeight * 0.38 + line.offsetHeight / 2;
      el.scrollTo({ top, behavior: smooth && effectiveMotion.value !== "off" ? "smooth" : "auto" });
    };

    const frame = (smooth: boolean) => {
      const t = audioTimeMs();
      const i = activeLineIndex(lyrics.lines, t);
      if (i !== active) {
        const from = Math.max(0, Math.min(active, i) - 5), to = Math.min(lineEls.length - 1, Math.max(active, i) + 5);
        for (let k = from; k <= to; k++) {
          const d = Math.abs(k - i);
          lineEls[k].dataset.d = d > 3 ? "far" : String(d);
          lineEls[k].classList.toggle("is-active", k === i);
          lineEls[k].classList.toggle("is-past", k < i);
        }
        active = i; word = -1;
        centre(i, smooth);
      }
      const line = lineEls[i];
      const ws = words[i];
      if (!line || !ws) return;
      const spans = line.children;
      // Words only move forward, except after a seek back inside the same line.
      let w = word < 0 || t < ws[word].start ? 0 : word;
      while (w < ws.length - 1 && t >= ws[w].end) w++;
      if (w !== word) {
        for (let k = 0; k < spans.length; k++) {
          spans[k].classList.toggle("sung", k < w);
          spans[k].classList.toggle("singing", k === w && t >= ws[w].start);
        }
        word = w;
      }
      const cur = ws[w];
      const p = cur && cur.end > cur.start ? Math.min(1, Math.max(0, (t - cur.start) / (cur.end - cur.start))) : 1;
      (spans[w] as HTMLElement | undefined)?.style.setProperty("--wp", `${(p * 100).toFixed(1)}%`);
      if (t >= (cur?.start ?? 0)) spans[w]?.classList.add("singing");
    };

    const loop = () => { frame(true); raf = requestAnimationFrame(loop); };
    const stop = () => cancelAnimationFrame(raf);
    // Initial placement without animation, then follow playback.
    frame(false);
    const unsubscribe = [
      playing.subscribe((p) => { stop(); if (p && document.visibilityState === "visible") raf = requestAnimationFrame(loop); }),
      positionMs.subscribe(() => { if (!playing.peek()) frame(true); }),
    ];
    const onVisibility = () => { stop(); if (playing.peek() && document.visibilityState === "visible") raf = requestAnimationFrame(loop); };
    document.addEventListener("visibilitychange", onVisibility);
    return () => {
      stop();
      unsubscribe.forEach((u) => u());
      document.removeEventListener("visibilitychange", onVisibility);
      el.removeEventListener("wheel", onUserScroll);
      el.removeEventListener("touchmove", onUserScroll);
    };
  }, [lyrics, words]);

  // Restyle without rebuilding lines when the mod changes.
  useSignalEffect(() => {
    const el = root.current;
    if (!el) return;
    const vars = cssVars(activeStyle.value.lyrics, activeFontFamily.value);
    for (const [k, v] of Object.entries(vars)) el.style.setProperty(k, v);
    for (const k of ["--ly-active", "--ly-inactive", "--ly-glow-color"]) if (!(k in vars)) el.style.removeProperty(k);
  });

  if (status !== "ready" || !lyrics || lyrics.lines.length === 0) {
    const message = status === "loading" ? "Looking for lyrics…" : status === "error" ? "Couldn't load lyrics. Check your connection." : status === "idle" ? "" : "No lyrics found for this song.";
    return <div class="lyrics lyrics-empty" ref={root}><p>{message}</p></div>;
  }

  return (
    <div ref={root} class={`lyrics ${lyrics.synced ? "is-synced" : "is-plain"} ${blur ? "has-blur" : ""}`} data-presentation={style.presentation} role="list" aria-label="Lyrics">
      {lyrics.lines.map((line, i) => (
        <p key={i} class="ly-line" data-d="far" role="listitem" onClick={lyrics.synced ? () => seek(line.start) : undefined}>
          {lyrics.synced ? words[i].map((w, k) => <span key={k} class="ly-w" data-text={w.text}>{w.text}</span>) : line.text}
        </p>
      ))}
    </div>
  );
}
