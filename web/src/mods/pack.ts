/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 *
 * Reads .yumamod packs (port of ModPackCodec.kt / ModAssets.kt). Entry names are checked before
 * anything is inflated, sizes are enforced while inflating (a zip bomb stops early), assets are
 * checked by their real bytes, and unknown files are ignored. script.js is kept as text and is
 * never executed.
 */
import type JSZip from "jszip";
import { assetRefs, isValidAssetRef, mapAssets, MAX_NAME_LENGTH, styleFromJson, type ModStyle } from "./style";

export const FORMAT_VERSION = 1;
export const MAX_ENTRIES = 64;
export const MAX_ENTRY_BYTES = 8 * 1024 * 1024;
export const MAX_TOTAL_BYTES = 20 * 1024 * 1024;
export const MAX_JSON_BYTES = 64 * 1024;
export const MAX_SCRIPT_BYTES = 256 * 1024;
export const MAX_IMAGE_DIMENSION = 4096;

export type ModError =
  | "FILE_TOO_LARGE" | "UNSUPPORTED_FILE_TYPE" | "IMAGE_INVALID" | "PACK_TOO_MANY_FILES" | "PACK_UNSAFE_PATH"
  | "PACK_DUPLICATE_FILES" | "PACK_TOO_LARGE" | "PACK_BAD_STYLE" | "PACK_BAD_MANIFEST" | "PACK_NO_MANIFEST"
  | "PACK_NEEDS_NEWER_APP" | "PACK_BAD_ID" | "PACK_NO_STYLE" | "PACK_NOT_A_ZIP";

export class ModException extends Error {
  constructor(readonly error: ModError) { super(error); this.name = "ModException"; }
}

export interface ModManifest {
  formatVersion: number; id: string; name: string; version: string; author: string; description: string; hasScript: boolean;
}

export interface ModPack {
  manifest: ModManifest;
  /** Asset refs are pack-relative (assets/<name>). */
  style: ModStyle;
  assets: Map<string, Uint8Array>;
  script: string | null;
}

const ID_PATTERN = /^[a-z0-9][a-z0-9._-]{0,63}$/;

/** The real format of the first bytes of a file, or null if it is not an allowed format. */
export function sniffExtension(b: Uint8Array): string | null {
  const at = (i: number) => (i < b.length ? b[i] : -1);
  const ascii = (start: number, text: string) => [...text].every((c, i) => at(start + i) === c.charCodeAt(0));
  if (at(0) === 0x89 && ascii(1, "PNG")) return "png";
  if (at(0) === 0xff && at(1) === 0xd8 && at(2) === 0xff) return "jpg";
  if (ascii(0, "GIF87a") || ascii(0, "GIF89a")) return "gif";
  if (ascii(0, "RIFF") && ascii(8, "WEBP")) return "webp";
  if (at(0) === 0 && at(1) === 1 && at(2) === 0 && at(3) === 0) return "ttf";
  if (ascii(0, "true")) return "ttf";
  if (ascii(0, "OTTO")) return "otf";
  return null;
}

const MIME: Record<string, string> = { png: "image/png", jpg: "image/jpeg", gif: "image/gif", webp: "image/webp", ttf: "font/ttf", otf: "font/otf" };
export const mimeFor = (bytes: Uint8Array) => MIME[sniffExtension(bytes) ?? ""] ?? "application/octet-stream";

export function isAssetEntry(name: string): boolean {
  return name.startsWith("assets/") && name.split("/").length === 2 && isValidAssetRef(name);
}

function isUnsafe(name: string): boolean {
  return name.includes("..") || name.startsWith("/") || name.includes("\\") || name.includes(":");
}

/** JSZip's chunked reader (present at runtime, missing from its typings). */
interface StreamHelper {
  on(event: "data", cb: (chunk: Uint8Array) => void): StreamHelper;
  on(event: "error", cb: (e: Error) => void): StreamHelper;
  on(event: "end", cb: () => void): StreamHelper;
  pause(): StreamHelper;
  resume(): StreamHelper;
}

/** Inflates one entry but stops as soon as it passes [limit]. */
function readCapped(file: JSZip.JSZipObject, limit: number): Promise<Uint8Array> {
  return new Promise((resolve, reject) => {
    const chunks: Uint8Array[] = [];
    let total = 0;
    const stream = (file as unknown as { internalStream(type: "uint8array"): StreamHelper }).internalStream("uint8array");
    stream
      .on("data", (chunk: Uint8Array) => {
        total += chunk.length;
        if (total > limit) { stream.pause(); reject(new ModException("FILE_TOO_LARGE")); return; }
        chunks.push(chunk);
      })
      .on("error", reject)
      .on("end", () => {
        const out = new Uint8Array(total);
        let offset = 0;
        for (const c of chunks) { out.set(c, offset); offset += c.length; }
        resolve(out);
      })
      .resume();
  });
}

function decodeManifest(bytes: Uint8Array): ModManifest {
  let raw: Record<string, unknown>;
  try { raw = JSON.parse(new TextDecoder().decode(bytes)); } catch { throw new ModException("PACK_BAD_MANIFEST"); }
  if (!raw || typeof raw !== "object" || typeof raw.id !== "string" || typeof raw.name !== "string") throw new ModException("PACK_BAD_MANIFEST");
  const text = (v: unknown, max: number, fallback = "") => (typeof v === "string" ? v : fallback).trim().slice(0, max);
  return {
    formatVersion: typeof raw.formatVersion === "number" ? raw.formatVersion : FORMAT_VERSION,
    id: text(raw.id, 64),
    name: text(raw.name, MAX_NAME_LENGTH),
    version: text(raw.version, 24, "1.0"),
    author: text(raw.author, 60),
    description: text(raw.description, 400),
    hasScript: raw.hasScript === true,
  };
}

/** Image size from the browser's decoder, or null if it cannot decode. */
export type ImageBounds = (bytes: Uint8Array, mime: string) => Promise<[number, number] | null>;

export const browserImageBounds: ImageBounds = async (bytes, mime) => {
  try {
    const bitmap = await createImageBitmap(new Blob([bytes as BlobPart], { type: mime }));
    const size: [number, number] = [bitmap.width, bitmap.height];
    bitmap.close();
    return size;
  } catch { return null; }
};

/** Checks an asset by its real bytes: allowed format for its ref and sane image dimensions. */
export async function validateAsset(name: string, bytes: Uint8Array, imageBounds: ImageBounds): Promise<boolean> {
  const sniffed = sniffExtension(bytes.subarray(0, 16));
  if (!sniffed) return false;
  const declared = name.slice(name.lastIndexOf(".") + 1).toLowerCase();
  const isFont = sniffed === "ttf" || sniffed === "otf";
  if (isFont !== (declared === "ttf" || declared === "otf")) return false;
  if (isFont) return true;
  const bounds = await imageBounds(bytes, MIME[sniffed]);
  return !!bounds && bounds.every((d) => d >= 1 && d <= MAX_IMAGE_DIMENSION);
}

export async function readPack(data: Blob | Uint8Array, imageBounds: ImageBounds = browserImageBounds): Promise<ModPack> {
  const size = data instanceof Blob ? data.size : data.length;
  if (size > MAX_TOTAL_BYTES) throw new ModException("PACK_TOO_LARGE");
  const { default: Zip } = await import("jszip");
  let zip: JSZip;
  try { zip = await Zip.loadAsync(data); } catch { throw new ModException("PACK_NOT_A_ZIP"); }

  const entries = Object.values(zip.files);
  if (entries.length > MAX_ENTRIES) throw new ModException("PACK_TOO_MANY_FILES");
  let manifest: ModManifest | null = null;
  let style: ModStyle | null = null;
  let script: string | null = null;
  const assets = new Map<string, Uint8Array>();
  const seen = new Set<string>();
  let total = 0;

  for (const entry of entries) {
    const name = entry.name;
    if (isUnsafe(name)) throw new ModException("PACK_UNSAFE_PATH");
    if (entry.dir) continue;
    if (seen.has(name)) throw new ModException("PACK_DUPLICATE_FILES");
    seen.add(name);
    const limit = name === "manifest.json" || name === "style.json" ? MAX_JSON_BYTES
      : name === "script.js" ? MAX_SCRIPT_BYTES
      : isAssetEntry(name) ? MAX_ENTRY_BYTES : 0;
    if (limit === 0) continue; // READMEs and OS metadata are skipped, never read.
    const bytes = await readCapped(entry, limit);
    total += bytes.length;
    if (total > MAX_TOTAL_BYTES) throw new ModException("PACK_TOO_LARGE");
    if (name === "manifest.json") manifest = decodeManifest(bytes);
    else if (name === "style.json") style = styleFromJson(new TextDecoder().decode(bytes)) ?? (() => { throw new ModException("PACK_BAD_STYLE"); })();
    else if (name === "script.js") script = new TextDecoder().decode(bytes);
    else assets.set(name, bytes);
  }

  if (!manifest) throw new ModException("PACK_NO_MANIFEST");
  if (manifest.formatVersion < 1 || manifest.formatVersion > FORMAT_VERSION) throw new ModException("PACK_NEEDS_NEWER_APP");
  if (!ID_PATTERN.test(manifest.id)) throw new ModException("PACK_BAD_ID");
  if (!style) throw new ModException("PACK_NO_STYLE");

  // Drop refs to assets that are missing or whose bytes don't match what they claim to be.
  const valid = new Set<string>();
  for (const [name, bytes] of assets) if (await validateAsset(name, bytes, imageBounds)) valid.add(name);
  const linked = mapAssets(style, (ref) => (valid.has(ref) ? ref : null));
  const used = new Set(assetRefs(linked));
  for (const name of [...assets.keys()]) if (!used.has(name)) assets.delete(name);
  return { manifest, style: linked, assets, script };
}

/** Writes a pack in the same layout the Android app reads. */
export async function writePack(pack: ModPack): Promise<Blob> {
  const { default: Zip } = await import("jszip");
  const zip = new Zip();
  zip.file("manifest.json", JSON.stringify({ ...pack.manifest, hasScript: pack.script != null }, null, 2));
  zip.file("style.json", JSON.stringify(pack.style));
  for (const [name, bytes] of pack.assets) if (isAssetEntry(name)) zip.file(name, bytes);
  if (pack.script != null) zip.file("script.js", pack.script);
  return zip.generateAsync({ type: "blob", compression: "DEFLATE" });
}

/** "Neon Night!" → "neon-night". */
export function idFromName(name: string): string {
  const slug = name.toLowerCase().replace(/[^a-z0-9]+/g, "-").replace(/^-+|-+$/g, "").slice(0, 48);
  return slug || "style";
}
