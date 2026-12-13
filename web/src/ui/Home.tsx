/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 *
 * Home: sections in the user's order, each a horizontal row. Rows reveal on scroll (policy in
 * motion/reveal.ts); items inside a row don't animate individually, which keeps scrolling smooth.
 */
import { useComputed } from "@preact/signals";
import type { ComponentChildren } from "preact";
import { forYouPicks, groupBy, type Group } from "../lib/foryou";
import { importing, tracks, type Track } from "../lib/library";
import { useReveal } from "../motion/reveal";
import { playQueue } from "../player/player";
import { forYouBubble, homeLayout, type HomeSectionId } from "../state/settings";
import { Cover, Icon } from "./common";

const TITLES: Record<HomeSectionId, string> = {
  continue: "Continue listening", forYou: "For you", recent: "Recently added", albums: "Albums", artists: "Artists", mostPlayed: "On repeat",
};

function Row({ id, title, children }: { id: string; title: string; children: ComponentChildren }) {
  const ref = useReveal<HTMLElement>(`home:${id}`);
  return (
    <section class="home-row" ref={ref} aria-label={title}>
      <h2 class="row-title">{title}</h2>
      <div class="row-scroller">{children}</div>
    </section>
  );
}

function TrackCard({ track, list, index }: { track: Track; list: Track[]; index: number }) {
  return (
    <button type="button" class="card" onClick={() => void playQueue(list, index)}>
      <Cover track={track} class="card-cover" />
      <span class="card-title">{track.title}</span>
      <span class="card-sub">{track.artist}</span>
    </button>
  );
}

function GroupCard({ group, round }: { group: Group; round?: boolean }) {
  return (
    <button type="button" class={`card ${round ? "is-round" : ""}`} onClick={() => void playQueue(group.tracks, 0)}>
      <Cover track={group.tracks.find((t) => t.hasCover) ?? group.tracks[0]} class="card-cover" />
      <span class="card-title">{group.title}</span>
      <span class="card-sub">{group.subtitle}</span>
    </button>
  );
}

export function EmptyLibrary({ onImport }: { onImport: () => void }) {
  return (
    <div class="empty">
      <div class="empty-badge"><Icon name="music" size={36} /></div>
      <h2>Your music, in the browser</h2>
      <p>Add songs from this device. They stay in this browser. Nothing gets uploaded. Add an <code>.lrc</code> file with the same name as a song and its lyrics are used first; otherwise synced lyrics come from LRCLIB.</p>
      <button type="button" class="btn-primary" onClick={onImport}><Icon name="add" size={20} /> Add music</button>
      <p class="hint">Or drop files anywhere on this page.</p>
    </div>
  );
}

export function Home({ onImport }: { onImport: () => void }) {
  const all = tracks.value;
  const rows = useComputed(() => {
    const list = tracks.value;
    return {
      continue: [...list].filter((t) => t.lastPlayedAt > 0).sort((a, b) => b.lastPlayedAt - a.lastPlayedAt).slice(0, 12),
      forYou: forYouPicks(list),
      recent: list.slice(0, 16),
      albums: groupBy(list, "album").slice(0, 16),
      artists: groupBy(list, "artist").slice(0, 16),
      mostPlayed: [...list].filter((t) => t.playCount > 1).sort((a, b) => b.playCount - a.playCount).slice(0, 12),
    };
  });

  if (all.length === 0) return importing.value ? <p class="status">Importing…</p> : <EmptyLibrary onImport={onImport} />;

  return (
    <div class="home">
      {homeLayout.value.filter((s) => s.visible).map(({ id }) => {
        // With the floating bubble on, For you lives in the bubble instead of a row.
        if (id === "forYou" && forYouBubble.value) return null;
        const title = TITLES[id];
        if (id === "albums" || id === "artists") {
          const groups = rows.value[id];
          if (groups.length === 0) return null;
          return <Row key={id} id={id} title={title}>{groups.map((g) => <GroupCard key={g.key} group={g} round={id === "artists"} />)}</Row>;
        }
        const list = rows.value[id];
        if (list.length === 0) return null;
        return <Row key={id} id={id} title={title}>{list.map((t, i) => <TrackCard key={t.id} track={t} list={list} index={i} />)}</Row>;
      })}
    </div>
  );
}
