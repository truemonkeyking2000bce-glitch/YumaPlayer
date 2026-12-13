/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 *
 * Port of designsystem/.../ui/mods/ModStyle.kt. A style.json from an Android .yumamod
 * reads the same here: every field has a safe default and sanitizeStyle() clamps anything
 * a file could set, so a malformed or hostile style can never break rendering.
 */

export const CURRENT_FORMAT_VERSION = 1;
export const MAX_NAME_LENGTH = 60;
const MAX_JSON_CHARS = 64 * 1024;
const MAX_COLORS = 4;

export const PRESENTATIONS = ["classic", "karaoke", "focus", "typewriter", "glow_pulse", "minimal"] as const;
export type LyricsPresentation = (typeof PRESENTATIONS)[number];
const FONT_SOURCES = ["app", "sans", "serif", "mono", "asset"] as const;
export type FontSource = (typeof FONT_SOURCES)[number];
const ALIGNS = ["auto", "start", "center", "end"] as const;
export type LyricsAlign = (typeof ALIGNS)[number];
const BACKGROUND_TYPES = ["none", "solid", "gradient", "image", "gif"] as const;
export type BackgroundType = (typeof BACKGROUND_TYPES)[number];

export interface FontSpec { source: FontSource; asset?: string }
export interface BackgroundSpec { type: BackgroundType; colors: string[]; asset?: string; dim: number }

export interface LyricsStyleSpec {
  presentation: LyricsPresentation;
  font: FontSpec;
  sizeScale: number;
  weight: number;
  lineSpacing?: number;
  align: LyricsAlign;
  activeColor?: string;
  inactiveColor?: string;
  inactiveAlpha?: number;
  glowColor?: string;
  glowStrength: number;
  blur?: boolean;
  blurStrength: number;
  animationSpeed: number;
  background: BackgroundSpec;
}

export interface PlaybarStyleSpec {
  background: BackgroundSpec;
  sliderStyle?: string;
  progressColor?: string;
  thickness: number;
  thumbGif?: string;
  decorationGif?: string;
}

export interface ModStyle {
  formatVersion: number;
  name: string;
  lyrics: LyricsStyleSpec;
  playbar: PlaybarStyleSpec;
}

export const GIF_EXTENSIONS = ["gif", "webp", "png"];
export const IMAGE_EXTENSIONS = ["png", "jpg", "jpeg", "webp", "gif"];
export const FONT_EXTENSIONS = ["ttf", "otf"];
const ALL_EXTENSIONS = [...IMAGE_EXTENSIONS, ...FONT_EXTENSIONS];
const SEGMENT = /^[A-Za-z0-9][A-Za-z0-9._-]{0,63}$/;

/** Relative, no traversal, no hidden or absolute paths, and an allowed extension. */
export function isValidAssetRef(ref: unknown, extensions: string[] = ALL_EXTENSIONS): ref is string {
  if (typeof ref !== "string" || ref.length === 0 || ref.length > 160) return false;
  if (ref.startsWith("/") || ref.includes("\\") || ref.includes(":")) return false;
  const segments = ref.split("/");
  if (segments.length > 4) return false;
  if (segments.some((s) => s === "." || s === ".." || !SEGMENT.test(s))) return false;
  const dot = ref.lastIndexOf(".");
  return dot >= 0 && extensions.includes(ref.slice(dot + 1).toLowerCase());
}

/** #RRGGBB or #AARRGGBB (Android order) → CSS rgba(), or null. */
export function parseColor(value: unknown): string | null {
  if (typeof value !== "string") return null;
  const hex = value.trim().replace(/^#/, "");
  if ((hex.length !== 6 && hex.length !== 8) || !/^[0-9a-fA-F]+$/.test(hex)) return null;
  const a = hex.length === 8 ? parseInt(hex.slice(0, 2), 16) / 255 : 1;
  const rgb = hex.slice(-6);
  const r = parseInt(rgb.slice(0, 2), 16), g = parseInt(rgb.slice(2, 4), 16), b = parseInt(rgb.slice(4, 6), 16);
  return `rgba(${r}, ${g}, ${b}, ${Math.round(a * 1000) / 1000})`;
}

function clampOr(value: unknown, min: number, max: number, fallback: number): number {
  if (typeof value !== "number" || !Number.isFinite(value)) return fallback;
  return Math.min(max, Math.max(min, value));
}

function oneOf<T extends string>(value: unknown, options: readonly T[], fallback: T): T {
  return options.includes(value as T) ? (value as T) : fallback;
}

const color = (v: unknown): string | undefined => (parseColor(v) ? (v as string) : undefined);
const obj = (v: unknown): Record<string, unknown> => (v && typeof v === "object" && !Array.isArray(v) ? (v as Record<string, unknown>) : {});

export const emptyBackground = (): BackgroundSpec => ({ type: "none", colors: [], dim: 0.35 });

export function sanitizeBackground(raw: unknown): BackgroundSpec {
  const r = obj(raw);
  const type = oneOf(r.type, BACKGROUND_TYPES, "none");
  const colors = (Array.isArray(r.colors) ? r.colors : []).slice(0, MAX_COLORS).filter((c): c is string => parseColor(c) !== null);
  const extensions = type === "gif" ? GIF_EXTENSIONS : IMAGE_EXTENSIONS;
  const asset = isValidAssetRef(r.asset, extensions) ? r.asset : undefined;
  const dim = clampOr(r.dim, 0, 0.9, 0.35);
  switch (type) {
    case "none": return emptyBackground();
    case "solid": return colors.length ? { type, colors: colors.slice(0, 1), dim } : emptyBackground();
    case "gradient": return colors.length >= 2 ? { type, colors, dim } : emptyBackground();
    default: return asset ? { type, colors: [], asset, dim } : emptyBackground();
  }
}

function sanitizeFont(raw: unknown): FontSpec {
  const r = obj(raw);
  const source = oneOf(r.source, FONT_SOURCES, "app");
  const asset = isValidAssetRef(r.asset, FONT_EXTENSIONS) ? r.asset : undefined;
  if (source === "asset") return asset ? { source, asset } : { source: "app" };
  return { source };
}

export function sanitizeLyrics(raw: unknown): LyricsStyleSpec {
  const r = obj(raw);
  const weight = typeof r.weight === "number" && Number.isFinite(r.weight) ? r.weight : 700;
  return {
    presentation: oneOf(r.presentation, PRESENTATIONS, "classic"),
    font: sanitizeFont(r.font),
    sizeScale: clampOr(r.sizeScale, 0.6, 1.6, 1),
    weight: Math.floor(Math.min(900, Math.max(300, weight)) / 100) * 100,
    lineSpacing: r.lineSpacing == null ? undefined : clampOr(r.lineSpacing, 1, 2, 1.333),
    align: oneOf(r.align, ALIGNS, "auto"),
    activeColor: color(r.activeColor),
    inactiveColor: color(r.inactiveColor),
    inactiveAlpha: r.inactiveAlpha == null ? undefined : clampOr(r.inactiveAlpha, 0, 1, 0.3),
    glowColor: color(r.glowColor),
    glowStrength: clampOr(r.glowStrength, 0, 2, 1),
    blur: typeof r.blur === "boolean" ? r.blur : undefined,
    blurStrength: clampOr(r.blurStrength, 0, 2, 1),
    animationSpeed: clampOr(r.animationSpeed, 0.5, 2, 1),
    background: sanitizeBackground(r.background),
  };
}

export function sanitizePlaybar(raw: unknown): PlaybarStyleSpec {
  const r = obj(raw);
  const slider = typeof r.sliderStyle === "string" && r.sliderStyle.length <= 32 && /^[\p{L}\p{N}]+$/u.test(r.sliderStyle);
  return {
    background: sanitizeBackground(r.background),
    sliderStyle: slider ? (r.sliderStyle as string) : undefined,
    progressColor: color(r.progressColor),
    thickness: clampOr(r.thickness, 0.75, 2, 1),
    thumbGif: isValidAssetRef(r.thumbGif, GIF_EXTENSIONS) ? r.thumbGif : undefined,
    decorationGif: isValidAssetRef(r.decorationGif, GIF_EXTENSIONS) ? r.decorationGif : undefined,
  };
}

export function sanitizeStyle(raw: unknown): ModStyle {
  const r = obj(raw);
  return {
    formatVersion: CURRENT_FORMAT_VERSION,
    name: (typeof r.name === "string" ? r.name : "").trim().slice(0, MAX_NAME_LENGTH),
    lyrics: sanitizeLyrics(r.lyrics),
    playbar: sanitizePlaybar(r.playbar),
  };
}

export const defaultStyle = (): ModStyle => sanitizeStyle({ name: "Default" });

/** Parses and sanitizes; returns null for anything that is not a usable style. */
export function styleFromJson(json: string | null | undefined): ModStyle | null {
  if (!json || !json.trim() || json.length > MAX_JSON_CHARS) return null;
  let raw: unknown;
  try { raw = JSON.parse(json); } catch { return null; }
  const version = obj(raw).formatVersion ?? CURRENT_FORMAT_VERSION;
  if (typeof version !== "number" || version < 1 || version > CURRENT_FORMAT_VERSION) return null;
  return sanitizeStyle(raw);
}

/** Every asset this style points at. */
export function assetRefs(style: ModStyle): string[] {
  const refs = [style.lyrics.font.asset, style.lyrics.background.asset, style.playbar.background.asset, style.playbar.thumbGif, style.playbar.decorationGif];
  return [...new Set(refs.filter((r): r is string => !!r))];
}

/** Rewrites every asset reference, dropping ones the transform maps to null. */
export function mapAssets(style: ModStyle, transform: (ref: string) => string | null): ModStyle {
  const t = (r?: string) => (r ? transform(r) ?? undefined : undefined);
  return sanitizeStyle({
    ...style,
    lyrics: { ...style.lyrics, font: { ...style.lyrics.font, asset: t(style.lyrics.font.asset) }, background: { ...style.lyrics.background, asset: t(style.lyrics.background.asset) } },
    playbar: { ...style.playbar, background: { ...style.playbar.background, asset: t(style.playbar.background.asset) }, thumbGif: t(style.playbar.thumbGif), decorationGif: t(style.playbar.decorationGif) },
  });
}

/**
 * Whether text over this background should be light ("dark" background) or dark ("light").
 * Solid/gradient use the colours' luminance; images and GIFs count as dark once the scrim is
 * strong enough. null = no background, keep the theme's colours.
 */
export function backgroundTone(spec: BackgroundSpec): "dark" | "light" | null {
  if (spec.type === "none") return null;
  if (spec.type === "image" || spec.type === "gif") return spec.dim >= 0.3 ? "dark" : null;
  const lum = spec.colors.map((c) => {
    const hex = c.trim().replace(/^#/, "").slice(-6);
    const [r, g, b] = [0, 2, 4].map((i) => {
      const v = parseInt(hex.slice(i, i + 2), 16) / 255;
      return v <= 0.03928 ? v / 12.92 : ((v + 0.055) / 1.055) ** 2.4;
    });
    return 0.2126 * r + 0.7152 * g + 0.0722 * b;
  });
  if (lum.length === 0) return null;
  return lum.reduce((a, b) => a + b, 0) / lum.length < 0.3 ? "dark" : "light";
}
