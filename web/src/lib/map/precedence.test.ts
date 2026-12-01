import { describe, expect, it } from "vitest";
import type { MarkerKind } from "./features";
import { MARKER_PRECEDENCE, markerBadge, markerKind, markerRank } from "./precedence";

const fav = { favorite: true, wantToGo: false };
const wtg = { favorite: false, wantToGo: true };
const none = { favorite: false, wantToGo: false };

describe("markerKind", () => {
  it("is plain when nothing applies", () => {
    expect(markerKind({})).toBe("plain");
    expect(markerKind({ mine: none, partner: none })).toBe("plain");
  });

  it("follows planned > joint visited > favorite/want-to-go > solo visited > plain", () => {
    const all = { planned: true, jointVisited: true, soloVisited: true, mine: fav, partner: wtg };
    expect(markerKind(all)).toBe("planned");
    expect(markerKind({ ...all, planned: false })).toBe("jointVisited");
    expect(markerKind({ ...all, planned: false, jointVisited: false })).toBe("favorite");
    expect(markerKind({ soloVisited: true, mine: wtg })).toBe("wantToGo");
    expect(markerKind({ soloVisited: true, mine: none })).toBe("soloVisited");
  });

  it("prefers a favorite to want-to-go, from either person", () => {
    expect(markerKind({ mine: wtg, partner: fav })).toBe("favorite");
    expect(markerKind({ partner: wtg })).toBe("wantToGo");
  });

  it("falls through to the next visible kind when a layer is off", () => {
    const visible = new Set<MarkerKind>(["favorite", "soloVisited", "plain"]);
    expect(markerKind({ planned: true, mine: fav }, visible)).toBe("favorite");
    expect(markerKind({ planned: true }, visible)).toBe("plain");
    expect(markerKind({ planned: true }, new Set<MarkerKind>(["favorite"]))).toBeNull();
    expect(markerKind({}, new Set<MarkerKind>())).toBeNull();
  });
});

describe("markerBadge", () => {
  it("shows who set the favorite or want-to-go", () => {
    expect(markerBadge("favorite", { mine: fav })).toBeNull();
    expect(markerBadge("favorite", { partner: fav })).toBe("partner");
    expect(markerBadge("favorite", { mine: fav, partner: fav })).toBe("both");
    expect(markerBadge("wantToGo", { mine: wtg, partner: wtg })).toBe("both");
  });

  it("only counts the flag the marker shows", () => {
    // I love it, my partner wants to go: the heart is mine alone.
    expect(markerBadge("favorite", { mine: fav, partner: wtg })).toBeNull();
  });

  it("has no badge on other kinds", () => {
    expect(markerBadge("planned", { partner: fav })).toBeNull();
    expect(markerBadge(null, { partner: fav })).toBeNull();
  });
});

describe("markerRank", () => {
  it("orders by precedence", () => {
    expect(MARKER_PRECEDENCE.map(markerRank)).toEqual([0, 1, 2, 3, 4, 5]);
  });
});
