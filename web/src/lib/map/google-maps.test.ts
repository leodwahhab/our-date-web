import { describe, expect, it } from "vitest";
import { googleMapsDirectionsUrl } from "./google-maps";

const cafe = { lat: -23.5623, lon: -46.6558 };
const park = { lat: -23.5874, lon: -46.6576 };
const bar = { lat: -23.55, lon: -46.6 };

function params(url: string | null) {
  expect(url).not.toBeNull();
  const parsed = new URL(url!);
  expect(`${parsed.origin}${parsed.pathname}`).toBe("https://www.google.com/maps/dir/");
  return parsed.searchParams;
}

describe("googleMapsDirectionsUrl", () => {
  it("has nothing to open without stops", () => {
    expect(googleMapsDirectionsUrl([], "WALK")).toBeNull();
  });

  it("goes from where we are to a single stop", () => {
    const p = params(googleMapsDirectionsUrl([cafe], "WALK"));
    expect(p.get("api")).toBe("1");
    expect(p.has("origin")).toBe(false);
    expect(p.get("destination")).toBe("-23.5623,-46.6558");
    expect(p.has("waypoints")).toBe(false);
    expect(p.get("travelmode")).toBe("walking");
  });

  it("goes from the first stop to the last through the others, in order", () => {
    const url = googleMapsDirectionsUrl([cafe, bar, park], "DRIVE");
    expect(url).toBe(
      "https://www.google.com/maps/dir/?api=1&origin=-23.5623%2C-46.6558&destination=-23.5874%2C-46.6576" +
        "&waypoints=-23.55%2C-46.6&travelmode=driving",
    );
    expect(params(url).get("waypoints")).toBe("-23.55,-46.6");
  });

  it("separates waypoints with a pipe and maps transit", () => {
    const p = params(googleMapsDirectionsUrl([cafe, bar, park, cafe], "TRANSIT"));
    expect(p.get("waypoints")).toBe("-23.55,-46.6|-23.5874,-46.6576");
    expect(p.get("destination")).toBe("-23.5623,-46.6558");
    expect(p.get("travelmode")).toBe("transit");
  });

  it("rounds coordinates and keeps at most 9 waypoints", () => {
    const many = Array.from({ length: 13 }, (_, i) => ({ lat: 1.123456789 + i, lon: 2 }));
    const p = params(googleMapsDirectionsUrl(many, "WALK"));
    expect(p.get("origin")).toBe("1.123457,2");
    expect(p.get("waypoints")!.split("|")).toHaveLength(9);
    expect(p.get("destination")).toBe("13.123457,2");
  });
});
