/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 *
 * User settings, persisted in localStorage. Mirrors the Android preferences where they exist.
 */
import { computed, effect, signal, type Signal } from "@preact/signals";

export type AnimationLevel = "off" | "subtle" | "full";
export type ThemeMode = "system" | "light" | "dark" | "black";
export type HomeSectionId = "continue" | "forYou" | "recent" | "albums" | "artists" | "mostPlayed";

export interface HomeSection { id: HomeSectionId; visible: boolean }

export const HOME_SECTION_IDS: HomeSectionId[] = ["continue", "forYou", "recent", "albums", "artists", "mostPlayed"];
export const DEFAULT_ACCENT = "#8b7cf6";

function persisted<T>(key: string, fallback: T, valid: (v: unknown) => v is T): Signal<T> {
  let initial = fallback;
  try {
    const raw = localStorage.getItem(`yuma.${key}`);
    if (raw != null) { const parsed = JSON.parse(raw); if (valid(parsed)) initial = parsed; }
  } catch { /* corrupt or blocked storage: keep the default */ }
  const s = signal(initial);
  effect(() => {
    try { localStorage.setItem(`yuma.${key}`, JSON.stringify(s.value)); } catch { /* storage full or blocked */ }
  });
  return s;
}

const isOneOf = <T extends string>(options: readonly T[]) => (v: unknown): v is T => options.includes(v as T);
const isBool = (v: unknown): v is boolean => typeof v === "boolean";
const isHex = (v: unknown): v is string => typeof v === "string" && /^#[0-9a-fA-F]{6}$/.test(v);

/** Keeps known ids once each, in order, and appends any new sections. */
export function normalizeLayout(v: unknown): HomeSection[] {
  const list = Array.isArray(v) ? v : [];
  const seen = new Set<HomeSectionId>();
  const out: HomeSection[] = [];
  for (const item of list) {
    const id = item?.id as HomeSectionId;
    if (HOME_SECTION_IDS.includes(id) && !seen.has(id)) { seen.add(id); out.push({ id, visible: item.visible !== false }); }
  }
  for (const id of HOME_SECTION_IDS) if (!seen.has(id)) out.push({ id, visible: true });
  return out;
}

export const animationLevel = persisted<AnimationLevel>("animationLevel", "subtle", isOneOf(["off", "subtle", "full"] as const));
export const themeMode = persisted<ThemeMode>("themeMode", "system", isOneOf(["system", "light", "dark", "black"] as const));
export const accent = persisted<string>("accent", DEFAULT_ACCENT, isHex);
export const forYouBubble = persisted<boolean>("forYouBubble", true, isBool);
export const blurInactiveLyrics = persisted<boolean>("blurInactiveLyrics", true, isBool);
export const homeLayout = persisted<HomeSection[]>("homeLayout", normalizeLayout([]), (v): v is HomeSection[] => Array.isArray(v));
homeLayout.value = normalizeLayout(homeLayout.value);

const reducedQuery = typeof matchMedia === "function" ? matchMedia("(prefers-reduced-motion: reduce)") : null;
export const systemReducedMotion = signal(reducedQuery?.matches ?? false);
reducedQuery?.addEventListener("change", (e) => { systemReducedMotion.value = e.matches; });

/** What actually runs: the system's reduce-motion setting forces Off, like the Android animator scale. */
export const effectiveMotion = computed<AnimationLevel>(() => (systemReducedMotion.value ? "off" : animationLevel.value));

export const isLowEndDevice =
  typeof navigator !== "undefined" &&
  ((navigator.hardwareConcurrency ?? 8) <= 4 || ((navigator as { deviceMemory?: number }).deviceMemory ?? 8) <= 3);
