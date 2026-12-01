import type { Map as MapLibreMap } from "maplibre-gl";
import type { MapFeature } from "@/lib/map/features";
import type { LatLon } from "@/lib/map/geo";

export const MARKER_SOURCE = "markers";
export const ROUTE_SOURCE = "route";

const HIGHLIGHT = "#fbbf24";
const SURFACE = "#26282d";
const MUTED = "#a1a1aa";

/** Adds the marker and route sources and layers. Call once the style has loaded. */
export function installMarkerLayers(map: MapLibreMap) {
  map.addSource(ROUTE_SOURCE, { type: "geojson", data: routeCollection(null) });
  map.addLayer({
    id: "route-line",
    type: "line",
    source: ROUTE_SOURCE,
    layout: { "line-cap": "round", "line-join": "round" },
    paint: { "line-color": HIGHLIGHT, "line-width": 4, "line-dasharray": [1.5, 1.5] },
  });

  map.addSource(MARKER_SOURCE, { type: "geojson", data: markerCollection([], null) });
  map.addLayer({
    id: "marker-points",
    type: "circle",
    source: MARKER_SOURCE,
    paint: {
      "circle-radius": ["case", ["==", ["get", "kind"], "plain"], 6, 9],
      "circle-color": ["case", ["==", ["get", "kind"], "plain"], SURFACE, HIGHLIGHT],
      "circle-stroke-color": ["case", ["get", "selected"], HIGHLIGHT, MUTED],
      "circle-stroke-width": ["case", ["get", "selected"], 3, 1.5],
    },
  });
}

/** Layers whose features can be clicked. */
export function interactiveLayers(map: MapLibreMap): string[] {
  return ["marker-clusters", "marker-points"].filter((id) => map.getLayer(id));
}

export function markerCollection(
  features: MapFeature[],
  selectedKey: string | null,
): GeoJSON.FeatureCollection<GeoJSON.Point> {
  return {
    type: "FeatureCollection",
    features: features.map((f) => ({
      type: "Feature",
      geometry: { type: "Point", coordinates: [f.lon, f.lat] },
      properties: {
        key: f.key,
        name: f.name,
        kind: f.kind,
        category: f.category,
        badge: f.badge ?? "",
        badgeText: f.badgeText ?? "",
        selected: f.key === selectedKey,
      },
    })),
  };
}

export function routeCollection(path: LatLon[] | null): GeoJSON.FeatureCollection<GeoJSON.LineString> {
  return {
    type: "FeatureCollection",
    features:
      path && path.length >= 2
        ? [
            {
              type: "Feature",
              geometry: { type: "LineString", coordinates: path.map((p) => [p.lon, p.lat]) },
              properties: {},
            },
          ]
        : [],
  };
}
