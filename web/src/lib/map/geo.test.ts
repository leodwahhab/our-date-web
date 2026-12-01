import { describe, expect, it } from "vitest";
import { FALLBACK_CENTER, isAreaTooLarge, parseCenter, roundBox } from "./geo";

describe("roundBox", () => {
  it("snaps outward to a 0.01° grid", () => {
    expect(roundBox({ south: -23.5671, west: -46.6612, north: -23.5523, east: -46.6401 })).toEqual({
      south: -23.57,
      west: -46.67,
      north: -23.55,
      east: -46.64,
    });
  });

  it("stays within valid coordinates", () => {
    expect(roundBox({ south: -89.999, west: -179.999, north: 89.999, east: 179.999 })).toEqual({
      south: -90,
      west: -180,
      north: 90,
      east: 180,
    });
  });
});

describe("isAreaTooLarge", () => {
  it("allows a neighbourhood and refuses a whole city", () => {
    expect(isAreaTooLarge({ south: -23.57, west: -46.66, north: -23.55, east: -46.64 })).toBe(false);
    expect(isAreaTooLarge({ south: -23.8, west: -46.9, north: -23.3, east: -46.3 })).toBe(true);
  });
});

describe("parseCenter", () => {
  it("reads lat,lon", () => {
    expect(parseCenter("-22.9068, -43.1729")).toEqual({ lat: -22.9068, lon: -43.1729 });
  });

  it("falls back on missing or bad values", () => {
    expect(parseCenter(undefined)).toEqual(FALLBACK_CENTER);
    expect(parseCenter("nope")).toEqual(FALLBACK_CENTER);
    expect(parseCenter("100,0")).toEqual(FALLBACK_CENTER);
  });
});
