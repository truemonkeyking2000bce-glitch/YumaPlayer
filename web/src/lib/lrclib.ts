/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 *
 * Synced lyrics from LRCLIB (public, CORS-enabled, no key). Results are cached in IndexedDB.
 */
import { parseLrc, type Lyrics } from "./lrc";
import { idbGet, idbPut } from "./db";

const API = "https://lrclib.net/api";

export interface LyricsQuery { title: string; artist: string; album?: string; durationSec?: number }

interface LrclibRecord { syncedLyrics?: string | null; plainLyrics?: string | null; instrumental?: boolean; duration?: number }

function fromRecord(r: LrclibRecord | null | undefined): Lyrics | null {
  if (!r) return null;
  if (r.syncedLyrics) return parseLrc(r.syncedLyrics);
  if (r.plainLyrics) return parseLrc(r.plainLyrics);
  return null;
}

const cacheKey = (q: LyricsQuery) => `${q.artist}\u0000${q.title}\u0000${Math.round(q.durationSec ?? 0)}`.toLowerCase();

async function getJson<T>(url: string, signal?: AbortSignal): Promise<T | null> {
  const res = await fetch(url, { signal });
  if (res.status === 404) return null;
  if (!res.ok) throw new Error(`LRCLIB ${res.status}`);
  return (await res.json()) as T;
}

/** Exact match first, then a search scored by synced lyrics and duration closeness. */
export async function fetchLyrics(q: LyricsQuery, signal?: AbortSignal): Promise<Lyrics | null> {
  const key = cacheKey(q);
  const cached = await idbGet<string>("lyrics", key);
  if (cached !== undefined) return cached ? parseLrc(cached) : null;

  const params = new URLSearchParams({ track_name: q.title, artist_name: q.artist });
  if (q.album) params.set("album_name", q.album);
  if (q.durationSec) params.set("duration", String(Math.round(q.durationSec)));
  let record = await getJson<LrclibRecord>(`${API}/get?${params}`, signal);

  if (!record || (!record.syncedLyrics && !record.plainLyrics)) {
    const search = new URLSearchParams({ track_name: q.title, artist_name: q.artist });
    const results = (await getJson<LrclibRecord[]>(`${API}/search?${search}`, signal)) ?? [];
    const score = (r: LrclibRecord) =>
      (r.syncedLyrics ? 100 : r.plainLyrics ? 10 : -1000) - (q.durationSec && r.duration ? Math.abs(r.duration - q.durationSec) : 0);
    record = results.sort((a, b) => score(b) - score(a))[0] ?? null;
  }
  const text = record?.syncedLyrics || record?.plainLyrics || "";
  await idbPut("lyrics", key, text);
  return fromRecord(record);
}
