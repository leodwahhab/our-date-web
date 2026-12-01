import { describe, expect, it } from "vitest";
import { buildMapFeatures } from "@/lib/map/features";
import { formatVisitedOn, visitedOnPrecision, visitMarkerInputs, type Visit } from "./visits";

describe("visit dates", () => {
  it("formats partial dates", () => {
    expect(formatVisitedOn("2024")).toBe("2024");
    expect(formatVisitedOn("2024-03")).toBe("March 2024");
    expect(formatVisitedOn("2024-03-15")).toBe("March 15, 2024");
    expect(formatVisitedOn(undefined)).toBeNull();
  });

  it("reads the precision", () => {
    expect(visitedOnPrecision(undefined)).toBe("none");
    expect(visitedOnPrecision("2024")).toBe("year");
    expect(visitedOnPrecision("2024-03")).toBe("month");
    expect(visitedOnPrecision("2024-03-15")).toBe("day");
  });
});

const place = (id: string) => ({
  id,
  provider: "osm",
  providerId: `N${id}`,
  name: id,
  lat: 0,
  lon: 0,
  category: "CAFE" as const,
});
const visit = (id: string, placeId: string, mine: boolean, joint: boolean): Visit => ({
  id,
  place: place(placeId),
  withPartner: joint,
  joint,
  mine,
  owner: { id: mine ? "a" : "b", displayName: mine ? "Ana" : "Bruno" },
  createdAt: "2026-12-01T00:00:00Z",
  updatedAt: "2026-12-01T00:00:00Z",
});

describe("visitMarkerInputs", () => {
  it("marks joint places as visited together and my solo ones as visited on my own", () => {
    const inputs = visitMarkerInputs([
      visit("v1", "cafe", true, true),
      visit("v2", "cafe", false, true),
      visit("v3", "park", true, false),
      visit("v4", "bar", true, false),
      visit("v5", "bar", false, true),
    ]);

    expect(inputs).toEqual([
      { place: place("cafe"), jointVisited: true },
      { place: place("park"), soloVisited: true },
      { place: place("bar"), soloVisited: true, jointVisited: true },
    ]);
  });

  it("never marks someone else's non-joint visit", () => {
    expect(visitMarkerInputs([visit("v1", "cafe", false, false)])).toEqual([]);
  });

  it("feeds buildMapFeatures with visited kinds and our place ids", () => {
    const features = buildMapFeatures({
      marked: [],
      pois: [],
      extras: visitMarkerInputs([visit("v1", "cafe", true, true), visit("v2", "park", true, false)]),
    });
    expect(features.map((f) => [f.name, f.kind, f.placeId])).toEqual([
      ["cafe", "jointVisited", "cafe"],
      ["park", "soloVisited", "park"],
    ]);
  });
});
