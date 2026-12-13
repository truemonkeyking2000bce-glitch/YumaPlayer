import { describe, expect, it } from "vitest";
import { activeLineIndex, parseLrc, wordsFor } from "../src/lib/lrc";

describe("parseLrc", () => {
  it("parses stamps, sorts lines and sets end times", () => {
    const l = parseLrc("[ar:Someone]\n[00:05.50]second\n[00:01.00]first\n");
    expect(l.synced).toBe(true);
    expect(l.lines.map((x) => [x.start, x.end, x.text])).toEqual([[1000, 5500, "first"], [5500, 10500, "second"]]);
  });

  it("expands several stamps on one line", () => {
    const l = parseLrc("[00:01.00][00:03.00]chorus\n[00:02.00]verse");
    expect(l.lines.map((x) => x.text)).toEqual(["chorus", "verse", "chorus"]);
  });

  it("applies [offset] (positive shows lyrics earlier)", () => {
    const l = parseLrc("[offset:+500]\n[00:02.00]a");
    expect(l.lines[0].start).toBe(1500);
  });

  it("reads 1-, 2- and 3-digit fractions as milliseconds", () => {
    const l = parseLrc("[00:01.5]a\n[00:02.25]b\n[00:03.125]c");
    expect(l.lines.map((x) => x.start)).toEqual([1500, 2250, 3125]);
  });

  it("parses enhanced word stamps", () => {
    const l = parseLrc("[00:01.00]<00:01.00>Hello <00:01.50>world\n[00:03.00]next");
    expect(l.lines[0].text).toBe("Hello world");
    expect(l.lines[0].words!.map((w) => [w.text.trim(), w.start, w.end])).toEqual([["Hello", 1000, 1500], ["world", 1500, 3000]]);
  });

  it("treats text without stamps as unsynced", () => {
    const l = parseLrc("just\nplain lyrics");
    expect(l.synced).toBe(false);
    expect(l.lines.map((x) => x.text)).toEqual(["just", "plain lyrics"]);
  });
});

describe("timing helpers", () => {
  const { lines } = parseLrc("[00:01.00]a\n[00:02.00]b\n[00:03.00]c");
  it("finds the active line", () => {
    expect(activeLineIndex(lines, 500)).toBe(-1);
    expect(activeLineIndex(lines, 1000)).toBe(0);
    expect(activeLineIndex(lines, 2999)).toBe(1);
    expect(activeLineIndex(lines, 99_000)).toBe(2);
  });

  it("spreads plain-line words across the line by length", () => {
    const words = wordsFor({ start: 0, end: 1000, text: "aa bb", words: null });
    expect(words.map((w) => [w.start, w.end])).toEqual([[0, 500], [500, 1000]]);
  });
});
