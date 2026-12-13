/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 *
 * "For you" picks from the local library: favour artists you play, skip what you just heard,
 * mix in songs you've never played, and stay stable for the day (no reshuffle per render).
 */
import type { Track } from "./library";

const HOUR = 3_600_000;

/** Small deterministic PRNG so picks are stable for a given seed. */
function mulberry32(seed: number) {
  return () => {
    seed |= 0; seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

export function forYouPicks(tracks: Track[], now = Date.now(), count = 12): Track[] {
  if (tracks.length === 0) return [];
  const artistPlays = new Map<string, number>();
  for (const t of tracks) artistPlays.set(t.artist, (artistPlays.get(t.artist) ?? 0) + t.playCount);
  const maxPlays = Math.max(1, ...artistPlays.values());
  const random = mulberry32(Math.floor(now / (24 * HOUR)));

  // Songs heard in the last two hours are left out, unless that would leave nothing.
  const notRecent = tracks.filter((t) => !(t.lastPlayedAt > 0 && now - t.lastPlayedAt < 2 * HOUR));
  const candidates = notRecent.length > 0 ? notRecent : tracks;
  const scored = candidates.map((t) => {
    const affinity = (artistPlays.get(t.artist) ?? 0) / maxPlays;
    const fresh = t.playCount === 0 ? 0.35 : 0;
    return { t, score: affinity * 0.6 + fresh + random() * 0.5 };
  });
  scored.sort((a, b) => b.score - a.score);

  // At most 3 songs per artist so one artist can't fill the list.
  const perArtist = new Map<string, number>();
  const picks: Track[] = [];
  for (const { t } of scored) {
    const n = perArtist.get(t.artist) ?? 0;
    if (n >= 3) continue;
    perArtist.set(t.artist, n + 1);
    picks.push(t);
    if (picks.length >= count) break;
  }
  return picks;
}

export interface Group { key: string; title: string; subtitle: string; tracks: Track[] }

export function groupBy(tracks: Track[], kind: "album" | "artist"): Group[] {
  const map = new Map<string, Group>();
  for (const t of tracks) {
    if (kind === "album" && !t.album) continue;
    const key = kind === "album" ? `${t.album}\u0000${t.artist}` : t.artist;
    let g = map.get(key);
    if (!g) {
      g = { key, title: kind === "album" ? t.album : t.artist, subtitle: kind === "album" ? t.artist : "", tracks: [] };
      map.set(key, g);
    }
    g.tracks.push(t);
  }
  const groups = [...map.values()];
  if (kind === "artist") for (const g of groups) g.subtitle = `${g.tracks.length} song${g.tracks.length === 1 ? "" : "s"}`;
  return groups.sort((a, b) => b.tracks.length - a.tracks.length || a.title.localeCompare(b.title));
}
