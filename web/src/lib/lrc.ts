/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 *
 * LRC parser: standard [mm:ss.xx] lines, several stamps per line, [offset:±ms], and
 * enhanced word stamps <mm:ss.xx> for karaoke-style fills.
 */

export interface LyricWord { text: string; start: number; end: number }
export interface LyricLine { start: number; end: number; text: string; words: LyricWord[] | null }
export interface Lyrics { synced: boolean; lines: LyricLine[] }

const LINE_STAMP = /\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?\]/g;
const WORD_STAMP = /<(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?>/g;
const OFFSET = /^\[offset:\s*([+-]?\d+)\s*\]$/i;
const META = /^\[[a-z]+:.*\]$/i;
/** How long the last line stays active when nothing follows it (ms). */
const LAST_LINE_MS = 5000;

function toMs(min: string, sec: string, frac?: string): number {
  const fraction = frac ? Number(frac.padEnd(3, "0").slice(0, 3)) : 0;
  return Number(min) * 60_000 + Number(sec) * 1000 + fraction;
}

function parseWords(body: string, lineStart: number): { text: string; words: LyricWord[] | null } {
  const stamps = [...body.matchAll(WORD_STAMP)];
  if (stamps.length === 0) return { text: body.trim(), words: null };
  const words: LyricWord[] = [];
  const leading = body.slice(0, stamps[0].index).trim();
  if (leading) words.push({ text: leading, start: lineStart, end: toMs(stamps[0][1], stamps[0][2], stamps[0][3]) });
  stamps.forEach((m, i) => {
    const next = stamps[i + 1];
    const text = body.slice(m.index! + m[0].length, next ? next.index : undefined);
    const start = toMs(m[1], m[2], m[3]);
    const end = next ? toMs(next[1], next[2], next[3]) : start;
    if (text.trim()) words.push({ text, start, end });
  });
  const clean = words.map((w) => w.text).join("").replace(/\s+/g, " ").trim();
  return { text: clean, words: words.length ? words : null };
}

export function parseLrc(source: string): Lyrics {
  let offset = 0;
  const lines: LyricLine[] = [];
  const plain: string[] = [];

  for (const raw of source.split(/\r?\n/)) {
    const line = raw.trim();
    if (!line) continue;
    const off = OFFSET.exec(line);
    if (off) { offset = Number(off[1]); continue; }
    const stamps = [...line.matchAll(LINE_STAMP)];
    if (stamps.length === 0) {
      if (!META.test(line)) plain.push(line);
      continue;
    }
    // Stamps lead the line; the body is whatever follows the last leading stamp.
    let bodyStart = 0;
    for (const m of stamps) { if (m.index === bodyStart) bodyStart += m[0].length; else break; }
    const body = line.slice(bodyStart);
    for (const m of stamps) {
      if (m.index! >= bodyStart) break;
      const start = toMs(m[1], m[2], m[3]);
      const { text, words } = parseWords(body, start);
      lines.push({ start, end: 0, text, words });
    }
  }

  if (lines.length === 0) {
    return { synced: false, lines: plain.map((text) => ({ start: 0, end: 0, text, words: null })) };
  }
  // [offset:+n] makes lyrics appear n ms earlier.
  lines.sort((a, b) => a.start - b.start);
  for (const l of lines) {
    l.start = Math.max(0, l.start - offset);
    l.words?.forEach((w) => { w.start = Math.max(0, w.start - offset); w.end = Math.max(0, w.end - offset); });
  }
  lines.forEach((l, i) => {
    l.end = i + 1 < lines.length ? lines[i + 1].start : l.start + LAST_LINE_MS;
    const last = l.words?.[l.words.length - 1];
    if (last && last.end <= last.start) last.end = l.end;
  });
  return { synced: true, lines };
}

/** Index of the line active at [ms], or -1 before the first line. Binary search. */
export function activeLineIndex(lines: LyricLine[], ms: number): number {
  let lo = 0, hi = lines.length - 1, found = -1;
  while (lo <= hi) {
    const mid = (lo + hi) >> 1;
    if (lines[mid].start <= ms) { found = mid; lo = mid + 1; } else hi = mid - 1;
  }
  return found;
}

/** 0..1 progress through [line] at [ms]. */
export function lineProgress(line: LyricLine, ms: number): number {
  const span = line.end - line.start;
  return span <= 0 ? 1 : Math.min(1, Math.max(0, (ms - line.start) / span));
}

/**
 * Word timings for a line. Lines without enhanced stamps get their words spread evenly over
 * the line's duration (weighted by length), so karaoke and typewriter work on plain LRC too.
 */
export function wordsFor(line: LyricLine): LyricWord[] {
  if (line.words) return line.words;
  const parts = line.text.match(/\S+\s*/g) ?? [];
  const totalChars = parts.reduce((n, p) => n + p.trim().length, 0) || 1;
  const span = Math.max(0, line.end - line.start);
  let cursor = line.start;
  return parts.map((text) => {
    const start = cursor;
    cursor += (span * text.trim().length) / totalChars;
    return { text, start, end: cursor };
  });
}
