/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 *
 * One <audio> element, a queue, and the Media Session API so lock-screen / headset / Control
 * Center controls work (iOS 15+, Android Chrome, desktop).
 */
import { batch, computed, signal } from "@preact/signals";
import { coverUrl, sourceFor, updateTrack, type Track } from "../lib/library";

export type RepeatMode = "off" | "all" | "one";

export const queue = signal<Track[]>([]);
export const index = signal(-1);
export const playing = signal(false);
export const buffering = signal(false);
export const positionMs = signal(0);
export const durationMs = signal(0);
export const shuffle = signal(false);
export const repeat = signal<RepeatMode>("off");
export const playbackError = signal<string | null>(null);
export const current = computed<Track | null>(() => queue.value[index.value] ?? null);

const audio = typeof Audio !== "undefined" ? new Audio() : (null as unknown as HTMLAudioElement);
let currentUrl: string | null = null;
let loadToken = 0;

/** Precise time for lyrics; read inside requestAnimationFrame instead of re-rendering on timeupdate. */
export const audioTimeMs = () => (audio ? audio.currentTime * 1000 : 0);

if (audio) {
  audio.preload = "auto";
  audio.addEventListener("play", () => { playing.value = true; setSessionState(); });
  audio.addEventListener("pause", () => { playing.value = false; setSessionState(); });
  audio.addEventListener("waiting", () => { buffering.value = true; });
  audio.addEventListener("playing", () => { buffering.value = false; });
  audio.addEventListener("timeupdate", () => { positionMs.value = audio.currentTime * 1000; });
  audio.addEventListener("durationchange", () => {
    durationMs.value = Number.isFinite(audio.duration) ? audio.duration * 1000 : 0;
    updatePositionState();
  });
  audio.addEventListener("ended", () => { void next(true); });
  audio.addEventListener("error", () => {
    if (!current.value) return;
    batch(() => { playing.value = false; buffering.value = false; playbackError.value = "This file can't be played in this browser."; });
  });
}

async function load(i: number, autoplay: boolean): Promise<void> {
  const track = queue.value[i];
  if (!track) return;
  const token = ++loadToken;
  batch(() => { index.value = i; positionMs.value = 0; durationMs.value = track.durationSec * 1000; playbackError.value = null; });
  const source = sourceFor(track);
  try {
    const url = await source.resolveStream(track);
    if (token !== loadToken) { source.release?.(url); return; }
    if (currentUrl) source.release?.(currentUrl);
    currentUrl = url;
    audio.src = url;
    void setSessionMetadata(track);
    if (autoplay) await audio.play();
    void updateTrack(track.id, { lastPlayedAt: Date.now(), playCount: track.playCount + 1 });
  } catch (e) {
    if (token !== loadToken) return;
    // Autoplay blocked (no user gesture yet) is not an error; the play button still works.
    if (e instanceof DOMException && e.name === "NotAllowedError") return;
    playbackError.value = e instanceof Error ? e.message : "Playback failed.";
  }
}

/** Replaces the queue and starts at [startIndex]. */
export function playQueue(tracks: Track[], startIndex = 0): Promise<void> {
  if (tracks.length === 0) return Promise.resolve();
  let list = tracks;
  let start = startIndex;
  if (shuffle.value) {
    const first = tracks[startIndex];
    list = [first, ...shuffled(tracks.filter((_, i) => i !== startIndex))];
    start = 0;
  }
  queue.value = list;
  return load(start, true);
}

export function togglePlay(): void {
  if (!current.value) return;
  if (audio.paused) void audio.play().catch(() => undefined);
  else audio.pause();
}

export async function next(fromEnded = false): Promise<void> {
  const q = queue.value;
  if (q.length === 0) return;
  if (fromEnded && repeat.value === "one") { audio.currentTime = 0; void audio.play(); return; }
  const n = index.value + 1;
  if (n < q.length) return load(n, true);
  if (repeat.value === "all") return load(0, true);
  if (fromEnded) playing.value = false;
}

export async function previous(): Promise<void> {
  // Like most players: restart the song unless we're in its first 3 seconds.
  if (audio.currentTime > 3 || index.value <= 0) { seek(0); return; }
  return load(index.value - 1, true);
}

export function seek(ms: number): void {
  if (!current.value) return;
  audio.currentTime = Math.max(0, ms / 1000);
  positionMs.value = audio.currentTime * 1000;
  updatePositionState();
}

export function cycleRepeat(): void {
  repeat.value = repeat.value === "off" ? "all" : repeat.value === "all" ? "one" : "off";
}

function shuffled<T>(items: T[]): T[] {
  const a = [...items];
  for (let i = a.length - 1; i > 0; i--) { const j = Math.floor(Math.random() * (i + 1)); [a[i], a[j]] = [a[j], a[i]]; }
  return a;
}

const session = typeof navigator !== "undefined" ? navigator.mediaSession : undefined;

async function setSessionMetadata(track: Track) {
  if (!session || typeof MediaMetadata === "undefined") return;
  const art = await coverUrl(track);
  session.metadata = new MediaMetadata({ title: track.title, artist: track.artist, album: track.album, artwork: art ? [{ src: art }] : [] });
}

function setSessionState() {
  if (session) session.playbackState = audio.paused ? "paused" : "playing";
}

function updatePositionState() {
  if (!session?.setPositionState || !Number.isFinite(audio.duration) || audio.duration <= 0) return;
  try { session.setPositionState({ duration: audio.duration, position: Math.min(audio.currentTime, audio.duration), playbackRate: audio.playbackRate }); } catch { /* unsupported */ }
}

if (session) {
  const handlers: [MediaSessionAction, MediaSessionActionHandler][] = [
    ["play", () => { if (current.value) void audio.play().catch(() => undefined); }],
    ["pause", () => audio.pause()],
    ["nexttrack", () => void next()],
    ["previoustrack", () => void previous()],
    ["seekto", (d) => { if (d.seekTime != null) seek(d.seekTime * 1000); }],
    ["seekforward", (d) => seek(audioTimeMs() + (d.seekOffset ?? 10) * 1000)],
    ["seekbackward", (d) => seek(audioTimeMs() - (d.seekOffset ?? 10) * 1000)],
  ];
  for (const [action, handler] of handlers) { try { session.setActionHandler(action, handler); } catch { /* unsupported action */ } }
}
