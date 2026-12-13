import JSZip from "jszip";
import { describe, expect, it } from "vitest";
import { idFromName, ModException, readPack, sniffExtension, writePack, type ImageBounds } from "../src/mods/pack";

const GIF = new Uint8Array([...new TextEncoder().encode("GIF89a"), 1, 0, 1, 0, 0, 0, 0]);
const PNG = new Uint8Array([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a, 0, 0, 0, 0]);
const bounds: ImageBounds = async () => [10, 10];
const manifest = { id: "neon", name: "Neon", version: "1.0", author: "me" };
const style = { name: "Neon", lyrics: { background: { type: "gif", asset: "assets/bg.gif" } }, playbar: { thumbGif: "assets/missing.gif" } };

async function zip(files: Record<string, string | Uint8Array>) {
  const z = new JSZip();
  for (const [k, v] of Object.entries(files)) z.file(k, v);
  return z.generateAsync({ type: "uint8array" });
}

async function errorOf(p: Promise<unknown>) {
  try { await p; } catch (e) { return e instanceof ModException ? e.error : String(e); }
  return "no error";
}

describe("readPack", () => {
  it("reads a pack, keeps linked assets and drops dangling refs", async () => {
    const pack = await readPack(await zip({ "manifest.json": JSON.stringify(manifest), "style.json": JSON.stringify(style), "assets/bg.gif": GIF, "assets/unused.png": PNG, "README.md": "hi", "script.js": "1+1" }), bounds);
    expect(pack.manifest.id).toBe("neon");
    expect(pack.style.lyrics.background.asset).toBe("assets/bg.gif");
    expect(pack.style.playbar.thumbGif).toBeUndefined();
    expect([...pack.assets.keys()]).toEqual(["assets/bg.gif"]);
    expect(pack.script).toBe("1+1");
  });

  it("drops assets whose bytes don't match", async () => {
    const pack = await readPack(await zip({ "manifest.json": JSON.stringify(manifest), "style.json": JSON.stringify(style), "assets/bg.gif": new TextEncoder().encode("<script>") }), bounds);
    expect(pack.style.lyrics.background.type).toBe("none");
    expect(pack.assets.size).toBe(0);
  });

  it("rejects bad packs", async () => {
    expect(await errorOf(readPack(await zip({ "style.json": "{}" }), bounds))).toBe("PACK_NO_MANIFEST");
    expect(await errorOf(readPack(await zip({ "manifest.json": JSON.stringify({ ...manifest, id: "Bad Id" }), "style.json": "{}" }), bounds))).toBe("PACK_BAD_ID");
    expect(await errorOf(readPack(await zip({ "manifest.json": JSON.stringify({ ...manifest, formatVersion: 9 }), "style.json": "{}" }), bounds))).toBe("PACK_NEEDS_NEWER_APP");
    expect(await errorOf(readPack(await zip({ "manifest.json": JSON.stringify(manifest) }), bounds))).toBe("PACK_NO_STYLE");
    expect(await errorOf(readPack(await zip({ "../evil.json": "{}" }), bounds))).toBe("PACK_UNSAFE_PATH");
    expect(await errorOf(readPack(new TextEncoder().encode("not a zip"), bounds))).toBe("PACK_NOT_A_ZIP");
  });

  it("stops inflating an entry past its limit", async () => {
    const big = "x".repeat(70 * 1024);
    expect(await errorOf(readPack(await zip({ "manifest.json": big }), bounds))).toBe("FILE_TOO_LARGE");
  });

  it("round-trips through writePack", async () => {
    const pack = await readPack(await zip({ "manifest.json": JSON.stringify(manifest), "style.json": JSON.stringify(style), "assets/bg.gif": GIF }), bounds);
    const again = await readPack(new Uint8Array(await (await writePack(pack)).arrayBuffer()), bounds);
    expect(again.style).toEqual(pack.style);
    expect(again.manifest.hasScript).toBe(false);
  });
});

describe("helpers", () => {
  it("sniffs real formats", () => {
    expect(sniffExtension(GIF)).toBe("gif");
    expect(sniffExtension(PNG)).toBe("png");
    expect(sniffExtension(new TextEncoder().encode("OTTO...."))).toBe("otf");
    expect(sniffExtension(new TextEncoder().encode("<html>"))).toBeNull();
  });
  it("builds ids from names", () => {
    expect(idFromName("Neon Night!")).toBe("neon-night");
    expect(idFromName("★★")).toBe("style");
  });
});
