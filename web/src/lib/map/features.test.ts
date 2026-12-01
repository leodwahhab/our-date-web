import { describe, expect, it } from "vitest";
import type { MapMarker, ProviderPlace } from "@/lib/places";
import { buildMapFeatures, type MarkerKind } from "./features";

const cafe: ProviderPlace = {
  provider: "osm",
  providerId: "N1",
  name: "Menta Café",
  lat: -23.56,
  lon: -46.65,
  category: "CAFE",
};
const bar: ProviderPlace = { ...cafe, providerId: "N2", name: "Bar do Zé", category: "BAR" };
const park: ProviderPlace = { ...cafe, providerId: "W3", name: "Parque", category: "PARK" };

function marked(place: ProviderPlace, id: string, mine: [boolean, boolean], partner: [boolean, boolean]): MapMarker {
  return {
    place: { id, ...place },
    mine: { favorite: mine[0], wantToGo: mine[1] },
    partner: { favorite: partner[0], wantToGo: partner[1] },
  };
}

const bruno = { id: "b", displayName: "Bruno Souza" };

describe("buildMapFeatures", () => {
  it("merges POIs with flagged places by provider ref", () => {
    const features = buildMapFeatures({
      marked: [marked(cafe, "p1", [false, false], [true, false])],
      partner: bruno,
      pois: [cafe, bar],
    });

    expect(features).toHaveLength(2);
    expect(features[0]).toMatchObject({
      key: "osm:N1",
      placeId: "p1",
      kind: "favorite",
      badge: "partner",
      badgeText: "BS",
    });
    expect(features[1]).toMatchObject({ key: "osm:N2", kind: "plain", badge: null, placeId: undefined });
  });

  it("applies visited and planned inputs from other features", () => {
    const features = buildMapFeatures({
      marked: [marked(cafe, "p1", [true, false], [false, false])],
      pois: [bar],
      extras: [
        { place: { id: "p1", ...cafe }, planned: true },
        { place: { id: "p2", ...bar }, soloVisited: true },
        { place: { id: "p3", ...park }, jointVisited: true },
        { place: { id: "p3", ...park }, soloVisited: true },
      ],
    });

    const kinds = Object.fromEntries(features.map((f) => [f.providerId, f.kind]));
    expect(kinds).toEqual({ N1: "planned", N2: "soloVisited", W3: "jointVisited" });
    expect(features.find((f) => f.providerId === "N2")?.placeId).toBe("p2");
  });

  it("hides toggled-off kinds", () => {
    const visible = new Set<MarkerKind>(["favorite", "wantToGo"]);
    const features = buildMapFeatures({
      marked: [marked(cafe, "p1", [false, true], [false, false])],
      pois: [bar],
      visible,
    });
    expect(features.map((f) => f.key)).toEqual(["osm:N1"]);
  });
});
