/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 *
 * Installed packs (IndexedDB), the active style, and object URLs / FontFaces for pack assets.
 */
import { signal } from "@preact/signals";
import { idbAll, idbDelete, idbPut } from "../lib/db";
import { mimeFor, readPack, writePack, type ModManifest, type ModPack } from "./pack";
import { defaultStyle, sanitizeStyle, type ModStyle } from "./style";

export interface StoredPack { manifest: ModManifest; style: ModStyle; assets: Record<string, Uint8Array>; script: string | null; installedAt: number }
export type ActiveMod = { kind: "none" } | { kind: "builtin"; name: string } | { kind: "pack"; id: string };

export const MAX_PACKS = 40;
export const installedPacks = signal<StoredPack[]>([]);
export const activeMod = signal<ActiveMod>(readActive());
export const activeStyle = signal<ModStyle>(defaultStyle());
/** Resolves an asset ref of the active style to a URL (or null). */
export const activeAssets = signal<(ref: string | undefined) => string | null>(() => null);
export const activeFontFamily = signal<string | null>(null);

export const BUILT_IN_STYLES: ModStyle[] = [
  { name: "Default" },
  { name: "Neon Night", lyrics: { presentation: "glow_pulse", activeColor: "#FFF5FBFF", glowColor: "#FF22E4FF", glowStrength: 1.6, background: { type: "gradient", colors: ["#FF0A0F2C", "#FF2A0B3D", "#FF061A2B"] } }, playbar: { progressColor: "#FF22E4FF", sliderStyle: "Stardust" } },
  { name: "Paper", lyrics: { presentation: "minimal", font: { source: "serif" }, weight: 600, activeColor: "#FF2B2620", inactiveColor: "#FF7A7064", background: { type: "solid", colors: ["#FFF3EDE2"] } }, playbar: { progressColor: "#FF8A6F4E", sliderStyle: "Simple" } },
  { name: "Spotlight", lyrics: { presentation: "focus", sizeScale: 1.15, glowStrength: 1.3 } },
  { name: "Typewriter", lyrics: { presentation: "typewriter", font: { source: "mono" }, weight: 500, align: "start", glowStrength: 0.4 } },
  { name: "Karaoke Bar", lyrics: { presentation: "karaoke", activeColor: "#FFFFE14D", glowColor: "#FFFF3DA5", glowStrength: 1.4, weight: 800 }, playbar: { progressColor: "#FFFF3DA5", thickness: 1.4 } },
].map(sanitizeStyle);

function readActive(): ActiveMod {
  try {
    const v = JSON.parse(localStorage.getItem("yuma.activeMod") ?? "null");
    if (v?.kind === "builtin" && typeof v.name === "string") return v;
    if (v?.kind === "pack" && typeof v.id === "string") return v;
  } catch { /* fall through */ }
  return { kind: "none" };
}

let urls: string[] = [];
let font: FontFace | null = null;

async function apply(): Promise<void> {
  urls.forEach((u) => URL.revokeObjectURL(u));
  urls = [];
  if (font) { document.fonts.delete(font); font = null; }
  const mod = activeMod.value;
  const pack = mod.kind === "pack" ? installedPacks.value.find((p) => p.manifest.id === mod.id) : undefined;
  const style = mod.kind === "builtin" ? BUILT_IN_STYLES.find((s) => s.name === mod.name) : pack?.style;
  activeStyle.value = style ?? defaultStyle();

  const assetUrls = new Map<string, string>();
  for (const [name, bytes] of Object.entries(pack?.assets ?? {})) {
    const url = URL.createObjectURL(new Blob([bytes as BlobPart], { type: mimeFor(bytes) }));
    urls.push(url);
    assetUrls.set(name, url);
  }
  activeAssets.value = (ref) => (ref ? assetUrls.get(ref) ?? null : null);

  activeFontFamily.value = null;
  const fontRef = activeStyle.value.lyrics.font.asset;
  const fontBytes = fontRef ? pack?.assets[fontRef] : undefined;
  if (fontBytes) {
    try {
      font = new FontFace("YumaModFont", fontBytes.slice().buffer as ArrayBuffer);
      await font.load();
      document.fonts.add(font);
      activeFontFamily.value = "YumaModFont";
    } catch { font = null; /* bad font: keep the app font */ }
  }
}

function setActive(mod: ActiveMod) {
  activeMod.value = mod;
  try { localStorage.setItem("yuma.activeMod", JSON.stringify(mod)); } catch { /* ignore */ }
  void apply();
}

export async function loadMods(): Promise<void> {
  const packs = await idbAll<StoredPack>("packs");
  installedPacks.value = packs.sort((a, b) => b.installedAt - a.installedAt);
  await apply();
}

export async function installPack(file: File): Promise<ModPack> {
  const pack = await readPack(file);
  const replacing = installedPacks.value.some((p) => p.manifest.id === pack.manifest.id);
  if (!replacing && installedPacks.value.length >= MAX_PACKS) throw new Error("TOO_MANY_PACKS");
  const stored: StoredPack = { manifest: pack.manifest, style: pack.style, assets: Object.fromEntries(pack.assets), script: pack.script, installedAt: Date.now() };
  await idbPut("packs", pack.manifest.id, stored);
  installedPacks.value = [stored, ...installedPacks.value.filter((p) => p.manifest.id !== pack.manifest.id)];
  setActive({ kind: "pack", id: pack.manifest.id });
  return pack;
}

export async function deletePack(id: string): Promise<void> {
  await idbDelete("packs", id);
  installedPacks.value = installedPacks.value.filter((p) => p.manifest.id !== id);
  if (activeMod.value.kind === "pack" && activeMod.value.id === id) setActive({ kind: "none" });
}

export const activatePack = (id: string) => setActive({ kind: "pack", id });
export const activateBuiltIn = (name: string) => setActive(name === "Default" ? { kind: "none" } : { kind: "builtin", name });
export const turnOffMods = () => setActive({ kind: "none" });

export async function exportPack(id: string): Promise<Blob | null> {
  const p = installedPacks.value.find((x) => x.manifest.id === id);
  if (!p) return null;
  return writePack({ manifest: p.manifest, style: p.style, assets: new Map(Object.entries(p.assets)), script: p.script });
}
