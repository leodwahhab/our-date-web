import { act, render } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import type { MapFeature } from "@/lib/map/features";
import GoogleMapView from "./google-map-view";

/** Stand-ins for the Maps JavaScript API and the clusterer: record calls, let tests fire events. */
const fake = vi.hoisted(() => {
  type Handler = () => void;
  const state = {
    mapOptions: null as null | Record<string, unknown>,
    handlers: new Map<string, Handler>(),
    markers: [] as FakeMarker[],
    clustered: new Set<FakeMarker>(),
    zoom: 15,
  };
  class FakeMarker {
    listeners = new Map<string, Handler>();
    constructor(public options: { content: HTMLElement; title?: string }) {
      state.markers.push(this);
    }
    addEventListener(event: string, handler: Handler) {
      this.listeners.set(event, handler);
    }
  }
  class FakeMap {
    constructor(_el: HTMLElement, options: Record<string, unknown>) {
      state.mapOptions = options;
    }
    addListener(event: string, handler: Handler) {
      state.handlers.set(event, handler);
      return { remove: () => state.handlers.delete(event) };
    }
    getBounds = () => ({
      getNorthEast: () => ({ lat: () => -23.5, lng: () => -46.6 }),
      getSouthWest: () => ({ lat: () => -23.6, lng: () => -46.7 }),
    });
    getCenter = () => ({ lat: () => -23.55, lng: () => -46.65 });
    getZoom = () => state.zoom;
    panTo = vi.fn();
    setZoom = vi.fn();
    setCenter = vi.fn();
  }
  class FakeClusterer {
    addMarkers(markers: FakeMarker[]) {
      markers.forEach((m) => state.clustered.add(m));
    }
    removeMarkers(markers: FakeMarker[]) {
      markers.forEach((m) => state.clustered.delete(m));
    }
    render() {}
    clearMarkers() {
      state.clustered.clear();
    }
  }
  return { state, FakeMap, FakeMarker, FakeClusterer };
});

vi.mock("@googlemaps/js-api-loader", () => ({
  setOptions: vi.fn(),
  importLibrary: vi.fn(async (name: string) =>
    name === "maps" ? { Map: fake.FakeMap, Polyline: vi.fn() } : { AdvancedMarkerElement: fake.FakeMarker },
  ),
}));
vi.mock("@googlemaps/markerclusterer", () => ({ MarkerClusterer: fake.FakeClusterer }));

function feature(key: string, name: string): MapFeature {
  return {
    key,
    provider: "google",
    providerId: key.split(":")[1],
    name,
    lat: -23.57,
    lon: -46.65,
    category: "CAFE",
    kind: "plain",
    badge: null,
    rank: 6,
  };
}

describe("GoogleMapView", () => {
  beforeEach(() => {
    fake.state.handlers.clear();
    fake.state.markers.length = 0;
    fake.state.clustered.clear();
    fake.state.mapOptions = null;
  });

  it("creates a dark Google map where Google's own icons don't open anything", async () => {
    render(<GoogleMapView initialCenter={{ lat: -23.55, lon: -46.63 }} features={[]} />);

    await vi.waitFor(() => expect(fake.state.mapOptions).not.toBeNull());
    expect(fake.state.mapOptions).toMatchObject({
      center: { lat: -23.55, lng: -46.63 },
      mapId: "DEMO_MAP_ID",
      colorScheme: "DARK",
      clickableIcons: false,
    });
  });

  it("reports the viewport when the map stops moving", async () => {
    const onViewportChange = vi.fn();
    render(
      <GoogleMapView initialCenter={{ lat: -23.55, lon: -46.63 }} features={[]} onViewportChange={onViewportChange} />,
    );
    await vi.waitFor(() => expect(fake.state.handlers.has("idle")).toBe(true));

    act(() => fake.state.handlers.get("idle")!());

    expect(onViewportChange).toHaveBeenCalledWith({
      box: { south: -23.6, west: -46.7, north: -23.5, east: -46.6 },
      center: { lat: -23.55, lon: -46.65 },
      zoom: 15,
    });
  });

  it("draws a named pin per place, selects on click and drops gone places", async () => {
    const onSelect = vi.fn();
    const a = feature("google:A", "Café A");
    const b = feature("google:B", "Café B");
    const { rerender } = render(
      <GoogleMapView initialCenter={{ lat: -23.55, lon: -46.63 }} features={[a, b]} onSelect={onSelect} />,
    );
    await vi.waitFor(() => expect(fake.state.clustered.size).toBe(2));
    const pinA = fake.state.markers.find((m) => m.options.title === "Café A")!;
    expect(pinA.options.content.querySelector(".od-pin-label")?.textContent).toBe("Café A");

    act(() => pinA.listeners.get("gmp-click")!());
    expect(onSelect).toHaveBeenCalledWith(a);

    rerender(<GoogleMapView initialCenter={{ lat: -23.55, lon: -46.63 }} features={[b]} onSelect={onSelect} />);
    await vi.waitFor(() => expect(fake.state.clustered.size).toBe(1));
    expect([...fake.state.clustered][0].options.title).toBe("Café B");
  });
});
