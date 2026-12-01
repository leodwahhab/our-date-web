import { act, render } from "@testing-library/react";
import { createRef } from "react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import type { MapFeature } from "@/lib/map/features";
import MapView, { type MapViewHandle } from "./map-view";

/** A stand-in for maplibre-gl's Map: records calls and lets tests fire events. */
const fake = vi.hoisted(() => {
  type Handler = (event?: unknown) => void;
  const state = {
    instance: null as null | Record<string, unknown>,
    handlers: new Map<string, Handler>(),
    sources: new Map<string, { setData: ReturnType<typeof vi.fn>; getClusterExpansionZoom: ReturnType<typeof vi.fn> }>(),
    layers: [] as string[],
    rendered: [] as unknown[],
  };
  class FakeMap {
    constructor(public options: unknown) {
      state.instance = this as unknown as Record<string, unknown>;
    }
    addControl = vi.fn();
    on = vi.fn((event: string, layerOrHandler: string | Handler, handler?: Handler) => {
      if (typeof layerOrHandler === "function") state.handlers.set(event, layerOrHandler);
      else state.handlers.set(`${event}:${layerOrHandler}`, handler!);
    });
    addSource = vi.fn((id: string) => {
      state.sources.set(id, { setData: vi.fn(), getClusterExpansionZoom: vi.fn().mockResolvedValue(16) });
    });
    getSource = (id: string) => state.sources.get(id);
    addLayer = vi.fn((layer: { id: string }) => state.layers.push(layer.id));
    getLayer = (id: string) => state.layers.includes(id);
    hasImage = () => false;
    addImage = vi.fn();
    queryRenderedFeatures = vi.fn(() => state.rendered);
    getBounds = () => ({ getSouth: () => -23.6, getWest: () => -46.7, getNorth: () => -23.5, getEast: () => -46.6 });
    getCenter = () => ({ lat: -23.55, lng: -46.65 });
    getZoom = () => 14;
    getCanvas = () => ({ style: {} });
    flyTo = vi.fn();
    jumpTo = vi.fn();
    easeTo = vi.fn();
    fitBounds = vi.fn();
    remove = vi.fn();
  }
  class LngLatBounds {
    points: unknown[] = [];
    extend(p: unknown) {
      this.points.push(p);
      return this;
    }
  }
  return { state, FakeMap, LngLatBounds };
});

vi.mock("maplibre-gl", () => ({
  Map: fake.FakeMap,
  NavigationControl: class {},
  LngLatBounds: fake.LngLatBounds,
  setWorkerUrl: vi.fn(),
}));
vi.mock("maplibre-gl/dist/maplibre-gl.css", () => ({}));
vi.mock("./marker-images", () => ({ addMarkerImages: vi.fn().mockResolvedValue(undefined) }));

const feature: MapFeature = {
  key: "osm:N1",
  placeId: "p1",
  provider: "osm",
  providerId: "N1",
  name: "Menta Café",
  lat: -23.56,
  lon: -46.65,
  category: "CAFE",
  kind: "favorite",
  badge: "partner",
  badgeText: "BS",
  rank: 2,
};

async function loadMap() {
  await act(async () => {
    fake.state.handlers.get("load")!();
    await Promise.resolve();
  });
}

describe("MapView", () => {
  beforeEach(() => {
    fake.state.handlers.clear();
    fake.state.sources.clear();
    fake.state.layers = [];
    fake.state.rendered = [];
  });

  it("draws clustered markers and reports the viewport", async () => {
    const onViewportChange = vi.fn();
    render(
      <MapView
        initialCenter={{ lat: -23.55, lon: -46.63 }}
        features={[feature]}
        selectedKey="osm:N1"
        onViewportChange={onViewportChange}
      />,
    );
    expect(fake.state.instance?.options).toMatchObject({ center: [-46.63, -23.55], zoom: 14 });

    await loadMap();

    expect(fake.state.layers).toEqual(
      expect.arrayContaining(["route-line", "marker-clusters", "marker-points", "marker-badges"]),
    );
    const data = fake.state.sources.get("markers")!.setData.mock.lastCall![0];
    expect(data.features[0]).toMatchObject({
      geometry: { coordinates: [-46.65, -23.56] },
      properties: { key: "osm:N1", kind: "favorite", badge: "partner", badgeText: "BS", selected: true },
    });
    expect(onViewportChange).toHaveBeenCalledWith({
      box: { south: -23.6, west: -46.7, north: -23.5, east: -46.6 },
      center: { lat: -23.55, lon: -46.65 },
      zoom: 14,
    });
  });

  it("selects a clicked marker, zooms into clusters and reports background clicks", async () => {
    const onSelect = vi.fn();
    const onBackgroundClick = vi.fn();
    render(
      <MapView
        initialCenter={{ lat: 0, lon: 0 }}
        features={[feature]}
        onSelect={onSelect}
        onBackgroundClick={onBackgroundClick}
      />,
    );
    await loadMap();
    const click = fake.state.handlers.get("click")!;

    fake.state.rendered = [{ properties: { key: "osm:N1" } }];
    click({ point: { x: 1, y: 1 } });
    expect(onSelect).toHaveBeenCalledWith(feature);

    fake.state.rendered = [{ properties: { cluster: true, cluster_id: 7 }, geometry: { coordinates: [1, 2] } }];
    await act(async () => click({ point: { x: 1, y: 1 } }));
    expect(fake.state.sources.get("markers")!.getClusterExpansionZoom).toHaveBeenCalledWith(7);

    fake.state.rendered = [];
    click({ point: { x: 1, y: 1 } });
    expect(onBackgroundClick).toHaveBeenCalled();
  });

  it("draws a route and exposes camera controls", async () => {
    const ref = createRef<MapViewHandle>();
    const { rerender } = render(<MapView ref={ref} initialCenter={{ lat: 0, lon: 0 }} features={[]} />);
    await loadMap();

    rerender(
      <MapView
        ref={ref}
        initialCenter={{ lat: 0, lon: 0 }}
        features={[]}
        route={[
          { lat: 1, lon: 2 },
          { lat: 3, lon: 4 },
        ]}
      />,
    );
    const route = fake.state.sources.get("route")!.setData.mock.lastCall![0];
    expect(route.features[0].geometry.coordinates).toEqual([
      [2, 1],
      [4, 3],
    ]);

    ref.current!.flyTo({ lat: 5, lon: 6 }, 16);
    expect(fake.state.instance?.flyTo).toHaveBeenCalledWith({ center: [6, 5], zoom: 16 });
    ref.current!.fitPoints([{ lat: 1, lon: 2 }]);
    expect(fake.state.instance?.fitBounds).toHaveBeenCalled();
  });
});
