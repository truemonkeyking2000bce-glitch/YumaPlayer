import { describe, expect, it } from "vitest";
import { forYouPicks, groupBy } from "../src/lib/foryou";
import type { Track } from "../src/lib/library";
import { normalizeLayout } from "../src/state/settings";

const track = (id: string, artist: string, extra: Partial<Track> = {}): Track => ({
  id, source: "local", title: id, artist, album: "", durationSec: 200, addedAt: 0, lastPlayedAt: 0, playCount: 0, hasCover: false, ...extra,
});

describe("forYouPicks", () => {
  const now = 1_800_000_000_000;
  const lib = [
    ...Array.from({ length: 6 }, (_, i) => track(`a${i}`, "A", { playCount: 5 })),
    track("b", "B"), track("c", "C"), track("just", "C", { lastPlayedAt: now - 60_000, playCount: 1 }),
  ];
  it("caps songs per artist and skips what was just played", () => {
    const picks = forYouPicks(lib, now);
    expect(picks.filter((t) => t.artist === "A").length).toBeLessThanOrEqual(3);
    expect(picks.map((t) => t.id)).not.toContain("just");
  });
  it("is stable within a day", () => {
    expect(forYouPicks(lib, now).map((t) => t.id)).toEqual(forYouPicks(lib, now + 1000).map((t) => t.id));
  });
});

describe("groupBy", () => {
  it("groups albums by album and artist, skipping tracks without one", () => {
    const groups = groupBy([track("1", "A", { album: "X" }), track("2", "A", { album: "X" }), track("3", "B", { album: "X" }), track("4", "A")], "album");
    expect(groups.map((g) => [g.title, g.subtitle, g.tracks.length])).toEqual([["X", "A", 2], ["X", "B", 1]]);
  });
});

describe("normalizeLayout", () => {
  it("drops unknown and duplicate sections and appends missing ones", () => {
    const layout = normalizeLayout([{ id: "albums", visible: false }, { id: "albums" }, { id: "bogus" }]);
    expect(layout[0]).toEqual({ id: "albums", visible: false });
    expect(layout).toHaveLength(6);
  });
});
