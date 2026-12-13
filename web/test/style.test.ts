import { describe, expect, it } from "vitest";
import { assetRefs, backgroundTone, isValidAssetRef, parseColor, sanitizeBackground, sanitizeStyle, styleFromJson } from "../src/mods/style";

describe("style.json", () => {
  it("clamps numbers and drops bad values like the Android app", () => {
    const s = sanitizeStyle({ name: "  x  ", lyrics: { sizeScale: 9, weight: 1234, presentation: "nope", activeColor: "red", glowStrength: Number.NaN }, playbar: { thickness: 0 } });
    expect(s.name).toBe("x");
    expect(s.lyrics.sizeScale).toBe(1.6);
    expect(s.lyrics.weight).toBe(900);
    expect(s.lyrics.presentation).toBe("classic");
    expect(s.lyrics.activeColor).toBeUndefined();
    expect(s.lyrics.glowStrength).toBe(1);
    expect(s.playbar.thickness).toBe(0.75);
  });

  it("keeps a background only when it is complete", () => {
    expect(sanitizeStyle({ lyrics: { background: { type: "gradient", colors: ["#FF000000"] } } }).lyrics.background.type).toBe("none");
    expect(sanitizeStyle({ lyrics: { background: { type: "gif", asset: "assets/a.gif", dim: 5 } } }).lyrics.background).toEqual({ type: "gif", colors: [], asset: "assets/a.gif", dim: 0.9 });
  });

  it("rejects unsafe asset refs", () => {
    for (const bad of ["../x.png", "/abs.png", "a\\b.png", "c:x.png", ".hidden.png", "a/b/c/d/e.png", "x.exe"]) expect(isValidAssetRef(bad)).toBe(false);
    expect(isValidAssetRef("packs/neon/assets/bg.webp")).toBe(true);
  });

  it("reads Android colours (#AARRGGBB)", () => {
    expect(parseColor("#80FF0000")).toBe("rgba(255, 0, 0, 0.502)");
    expect(parseColor("#00ff00")).toBe("rgba(0, 255, 0, 1)");
    expect(parseColor("#12345")).toBeNull();
  });

  it("rejects newer formats and junk", () => {
    expect(styleFromJson('{"formatVersion": 2}')).toBeNull();
    expect(styleFromJson("{not json")).toBeNull();
    expect(styleFromJson('{"lyrics":{"font":{"source":"asset","asset":"assets/f.ttf"}},"playbar":{"thumbGif":"assets/t.gif"}}')!.playbar.thumbGif).toBe("assets/t.gif");
  });

  it("lists asset refs once", () => {
    const s = sanitizeStyle({ lyrics: { background: { type: "image", asset: "assets/a.png" } }, playbar: { background: { type: "image", asset: "assets/a.png" }, decorationGif: "assets/d.gif" } });
    expect(assetRefs(s)).toEqual(["assets/a.png", "assets/d.gif"]);
  });
});

describe("backgroundTone", () => {
  it("picks readable text for mod backgrounds", () => {
    expect(backgroundTone(sanitizeBackground({ type: "gradient", colors: ["#FF0A0F2C", "#FF2A0B3D"] }))).toBe("dark");
    expect(backgroundTone(sanitizeBackground({ type: "solid", colors: ["#FFF3EDE2"] }))).toBe("light");
    expect(backgroundTone(sanitizeBackground({ type: "gif", asset: "assets/a.gif", dim: 0.45 }))).toBe("dark");
    expect(backgroundTone(sanitizeBackground({ type: "none" }))).toBeNull();
  });
});
