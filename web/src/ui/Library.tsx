/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */
import { useComputed, useSignal } from "@preact/signals";
import { importing, removeTrack, tracks } from "../lib/library";
import { current, playQueue } from "../player/player";
import { Cover, formatTime, Icon, IconButton } from "./common";
import { EmptyLibrary } from "./Home";

export function Library({ onImport }: { onImport: () => void }) {
  const query = useSignal("");
  const filtered = useComputed(() => {
    const q = query.value.trim().toLowerCase();
    const list = [...tracks.value].sort((a, b) => a.title.localeCompare(b.title));
    return q ? list.filter((t) => `${t.title} ${t.artist} ${t.album}`.toLowerCase().includes(q)) : list;
  });
  if (tracks.value.length === 0 && !importing.value) return <EmptyLibrary onImport={onImport} />;

  return (
    <div class="library">
      <div class="library-bar">
        <input type="search" class="search" placeholder={`Search ${tracks.value.length} songs`} value={query.value} onInput={(e) => { query.value = (e.target as HTMLInputElement).value; }} aria-label="Search library" />
        <button type="button" class="btn-tonal" onClick={onImport}><Icon name="add" size={18} /> Add</button>
      </div>
      {importing.value && <p class="status">Importing {importing.value.done} of {importing.value.total}…</p>}
      <ul class="track-list">
        {filtered.value.map((t, i) => (
          <li key={t.id} class={current.value?.id === t.id ? "is-current" : ""}>
            <button type="button" class="list-row" onClick={() => void playQueue(filtered.value, i)}>
              <Cover track={t} size={44} />
              <span class="list-text"><span class="list-title">{t.title}</span><span class="list-sub">{t.artist}{t.album ? ` · ${t.album}` : ""}</span></span>
              <span class="list-meta">{t.durationSec ? formatTime(t.durationSec * 1000) : ""}</span>
            </button>
            <IconButton icon="trash" label={`Remove ${t.title}`} size={20} onClick={() => { if (confirm(`Remove "${t.title}" from this browser?`)) void removeTrack(t.id); }} />
          </li>
        ))}
      </ul>
    </div>
  );
}
