import { describe, expect, it } from "vitest";
import type { MapFeature } from "@/lib/map/features";
import { basemapFor } from "@/lib/map/basemap";
import { clusterElement, pinElement } from "./google-pins";

const feature: MapFeature = {
  key: "google:ChIJabc",
  provider: "google",
  providerId: "ChIJabc",
  name: "<b>Bar</b> B",
  lat: -23.57,
  lon: -46.65,
  category: "BAR",
  kind: "favorite",
  badge: "both",
  badgeText: "BS",
  rank: 3,
};

describe("pinElement", () => {
  it("shows the artwork, the partner badge and the name as text", () => {
    const el = pinElement(feature, true);

    expect(el.dataset.key).toBe("google:ChIJabc");
    expect(el.dataset.selected).toBe("true");
    expect(el.dataset.anchor).toBe("center");
    expect(el.querySelector("img")?.getAttribute("src")).toMatch(/^data:image\/svg\+xml/);
    expect(el.querySelector(".od-pin-badge")?.textContent).toBe("BS");
    const label = el.querySelector(".od-pin-label");
    expect(label?.textContent).toBe("<b>Bar</b> B");
    expect(label?.querySelector("b")).toBeNull();
  });

  it("anchors tall pins at their tip and leaves out an absent badge", () => {
    const el = pinElement({ ...feature, kind: "planned", badge: null, badgeText: undefined }, false);

    expect(el.dataset.anchor).toBe("bottom");
    expect(el.querySelector(".od-pin-badge")).toBeNull();
  });
});

describe("clusterElement", () => {
  it("sizes by count and abbreviates thousands", () => {
    expect(clusterElement(3).dataset.size).toBe("s");
    expect(clusterElement(12).dataset.size).toBe("m");
    expect(clusterElement(1500).textContent).toBe("1k");
  });
});

describe("basemapFor", () => {
  it("uses the Google map only with a key", () => {
    expect(basemapFor("abc")).toBe("GOOGLE");
    expect(basemapFor("")).toBe("OSM");
  });
});
