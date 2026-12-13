/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 *
 * The music library. Tracks come from a Source; today that is files on this device. Other
 * sources (a self-hosted server, an official service SDK) implement the same interface.
 */
import { signal } from "@preact/signals";
import { idbAll, idbDelete, idbGet, idbPut, requestPersistentStorage } from "./db";

export interface Track {
  id: string;
  source: string;
  title: string;
  artist: string;
  album: string;
  durationSec: number;
  addedAt: number;
  lastPlayedAt: number;
  playCount: number;
  hasCover: boolean;
  /** LRC shipped next to the audio file, preferred over online lookup. */
  localLrc?: string;
}

export interface Source {
  readonly id: string;
  readonly label: string;
  /** A URL the <audio> element can play. Caller revokes object URLs via release(). */
  resolveStream(track: Track): Promise<string>;
  release?(url: string): void;
}

export const tracks = signal<Track[]>([]);
export const importing = signal<{ done: number; total: number } | null>(null);

const AUDIO_EXT = /\.(mp3|m4a|aac|flac|ogg|oga|opus|wav|webm)$/i;
const LRC_EXT = /\.lrc$/i;
const MAX_AUDIO_BYTES = 300 * 1024 * 1024;

export const localSource: Source = {
  id: "local",
  label: "This device",
  async resolveStream(track) {
    const blob = await idbGet<Blob>("audio", track.id);
    if (!blob) throw new Error("Audio file is missing from this browser's storage.");
    return URL.createObjectURL(blob);
  },
  release: (url) => URL.revokeObjectURL(url),
};

const sources = new Map<string, Source>([[localSource.id, localSource]]);
export const sourceFor = (track: Track): Source => sources.get(track.source) ?? localSource;

export async function loadLibrary(): Promise<void> {
  const all = await idbAll<Track>("tracks");
  tracks.value = all.sort((a, b) => b.addedAt - a.addedAt);
}

const baseName = (name: string) => name.replace(/\.[^.]+$/, "").toLowerCase();

async function trackId(file: File): Promise<string> {
  // Same file imported twice maps to the same id (name + size + first 64 KB).
  const head = new Uint8Array(await file.slice(0, 65536).arrayBuffer());
  const seed = new TextEncoder().encode(`${file.name}|${file.size}|`);
  const data = new Uint8Array(seed.length + head.length);
  data.set(seed); data.set(head, seed.length);
  const digest = new Uint8Array(await crypto.subtle.digest("SHA-256", data));
  return [...digest.slice(0, 12)].map((b) => b.toString(16).padStart(2, "0")).join("");
}

/** Imports audio files (and matching .lrc files picked with them). Returns how many were added. */
export async function importFiles(files: File[]): Promise<number> {
  const audio = files.filter((f) => AUDIO_EXT.test(f.name) && f.size <= MAX_AUDIO_BYTES);
  const lrcByName = new Map<string, File>(files.filter((f) => LRC_EXT.test(f.name)).map((f) => [baseName(f.name), f]));
  if (audio.length === 0) return 0;
  void requestPersistentStorage();
  const { parseBlob } = await import("music-metadata");
  importing.value = { done: 0, total: audio.length };
  let added = 0;
  const known = new Set(tracks.value.map((t) => t.id));
  try {
    for (const file of audio) {
      const id = await trackId(file);
      if (!known.has(id)) {
        let meta: Awaited<ReturnType<typeof parseBlob>> | null = null;
        try { meta = await parseBlob(file, { duration: true, skipCovers: false }); } catch { meta = null; }
        const picture = meta?.common.picture?.[0];
        const lrc = lrcByName.get(baseName(file.name));
        const track: Track = {
          id,
          source: localSource.id,
          title: meta?.common.title?.trim() || baseName(file.name).replace(/[_]+/g, " "),
          artist: meta?.common.artist?.trim() || meta?.common.albumArtist?.trim() || "Unknown artist",
          album: meta?.common.album?.trim() || "",
          durationSec: meta?.format.duration ?? 0,
          addedAt: Date.now(),
          lastPlayedAt: 0,
          playCount: 0,
          hasCover: !!picture,
          localLrc: lrc ? await lrc.text() : undefined,
        };
        await idbPut("audio", id, file);
        if (picture) await idbPut("covers", id, new Blob([picture.data as BlobPart], { type: picture.format }));
        await idbPut("tracks", id, track);
        known.add(id);
        added++;
      }
      importing.value = { done: importing.value!.done + 1, total: audio.length };
    }
  } finally {
    importing.value = null;
    await loadLibrary();
  }
  return added;
}

export async function updateTrack(id: string, patch: Partial<Track>): Promise<void> {
  const current = tracks.value.find((t) => t.id === id);
  if (!current) return;
  const next = { ...current, ...patch };
  await idbPut("tracks", id, next);
  tracks.value = tracks.value.map((t) => (t.id === id ? next : t));
}

export async function removeTrack(id: string): Promise<void> {
  await Promise.all([idbDelete("tracks", id), idbDelete("audio", id), idbDelete("covers", id)]);
  tracks.value = tracks.value.filter((t) => t.id !== id);
}

const coverUrls = new Map<string, Promise<string | null>>();
/** Object URL for a track's cover art; cached for the session. */
export function coverUrl(track: Track): Promise<string | null> {
  if (!track.hasCover) return Promise.resolve(null);
  let url = coverUrls.get(track.id);
  if (!url) {
    url = idbGet<Blob>("covers", track.id).then((b) => (b ? URL.createObjectURL(b) : null));
    coverUrls.set(track.id, url);
  }
  return url;
}
