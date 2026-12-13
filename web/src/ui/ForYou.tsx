/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 *
 * The floating "For you" bubble and its panel (can be turned off in Settings).
 */
import { useComputed } from "@preact/signals";
import { useEffect, useState } from "preact/hooks";
import { forYouPicks } from "../lib/foryou";
import { tracks } from "../lib/library";
import { current, playQueue } from "../player/player";
import { Cover, Icon, IconButton } from "./common";

export function ForYouBubble() {
  const [open, setOpen] = useState(false);
  const picks = useComputed(() => forYouPicks(tracks.value));
  useEffect(() => {
    if (!open) return;
    const onKey = (e: KeyboardEvent) => { if (e.key === "Escape") setOpen(false); };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [open]);
  if (picks.value.length === 0) return null;

  return (
    <>
      <button type="button" class={`fy-bubble ${current.value ? "above-player" : ""}`} aria-label="For you" aria-expanded={open} onClick={() => setOpen(!open)}>
        <Icon name="sparkle" size={24} />
      </button>
      {open && (
        <div class="fy-scrim" onClick={() => setOpen(false)}>
          <div class="fy-panel" role="dialog" aria-label="For you" onClick={(e) => e.stopPropagation()}>
            <header>
              <h2>For you</h2>
              <button type="button" class="btn-tonal" onClick={() => { void playQueue(picks.value, 0); setOpen(false); }}>
                <Icon name="play" size={18} /> Play all
              </button>
              <IconButton icon="close" label="Close" onClick={() => setOpen(false)} />
            </header>
            <ul class="fy-list">
              {picks.value.map((t, i) => (
                <li key={t.id}>
                  <button type="button" class="list-row" onClick={() => { void playQueue(picks.value, i); setOpen(false); }}>
                    <Cover track={t} size={44} />
                    <span class="list-text"><span class="list-title">{t.title}</span><span class="list-sub">{t.artist}</span></span>
                  </button>
                </li>
              ))}
            </ul>
          </div>
        </div>
      )}
    </>
  );
}
