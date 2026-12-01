import type { Map as MapLibreMap } from "maplibre-gl";
import type { MapFeature } from "@/lib/map/features";
import type { LatLon } from "@/lib/map/geo";
import { addMarkerImages } from "./marker-images";

export const MARKER_SOURCE = "markers";
export const ROUTE_SOURCE = "route";

const FONT = ["Noto Sans Bold"];
const C = {
  background: "#1c1d21",
  surface: "#26282d",
  foreground: "#f4f1ec",
  muted: "#a1a1aa",
  highlight: "#fbbf24",
};

const PIN_KINDS = ["jointVisited", "planned", "soloVisited"];

/**
 * Adds the route line and the clustered marker layers. Call once the style has loaded.
 * Layers, bottom to top: route-line, marker-clusters (+ count), marker-selected (yellow ring),
 * marker-points (icon by kind, POIs by category), marker-badges (partner initials).
 */
export async function installMarkerLayers(map: MapLibreMap) {
  await addMarkerImages(map);

  map.addSource(ROUTE_SOURCE, { type: "geojson", data: routeCollection(null) });
  map.addLayer({
    id: "route-line",
    type: "line",
    source: ROUTE_SOURCE,
    layout: { "line-cap": "round", "line-join": "round" },
    paint: { "line-color": C.highlight, "line-width": 4, "line-dasharray": [1.5, 1.5] },
  });

  map.addSource(MARKER_SOURCE, {
    type: "geojson",
    data: markerCollection([], null),
    cluster: true,
    clusterRadius: 44,
    clusterMaxZoom: 14,
  });

  map.addLayer({
    id: "marker-clusters",
    type: "circle",
    source: MARKER_SOURCE,
    filter: ["has", "point_count"],
    paint: {
      "circle-color": C.surface,
      "circle-stroke-color": C.muted,
      "circle-stroke-width": 1.5,
      "circle-radius": ["step", ["get", "point_count"], 16, 10, 20, 50, 24],
    },
  });
  map.addLayer({
    id: "marker-cluster-count",
    type: "symbol",
    source: MARKER_SOURCE,
    filter: ["has", "point_count"],
    layout: {
      "text-field": ["get", "point_count_abbreviated"],
      "text-font": FONT,
      "text-size": 13,
      "text-allow-overlap": true,
    },
    paint: { "text-color": C.foreground },
  });

  map.addLayer({
    id: "marker-selected",
    type: "circle",
    source: MARKER_SOURCE,
    filter: ["all", ["!", ["has", "point_count"]], ["==", ["get", "selected"], true]],
    paint: {
      "circle-radius": 22,
      "circle-color": "rgba(251, 191, 36, 0.18)",
      "circle-stroke-color": C.highlight,
      "circle-stroke-width": 2.5,
    },
  });

  map.addLayer({
    id: "marker-points",
    type: "symbol",
    source: MARKER_SOURCE,
    filter: ["!", ["has", "point_count"]],
    layout: {
      "icon-image": [
        "case",
        ["==", ["get", "kind"], "plain"],
        ["concat", "poi-", ["get", "category"]],
        ["concat", "marker-", ["get", "kind"]],
      ],
      "icon-anchor": ["case", ["in", ["get", "kind"], ["literal", PIN_KINDS]], "bottom", "center"],
      "icon-allow-overlap": true,
      "symbol-sort-key": ["*", -1, ["get", "rank"]],
      "text-field": ["step", ["zoom"], "", 15.5, ["get", "name"]],
      "text-font": FONT,
      "text-size": 12,
      "text-anchor": "top",
      "text-offset": [0, 1.1],
      "text-optional": true,
      "text-max-width": 9,
    },
    paint: {
      "text-color": C.foreground,
      "text-halo-color": C.background,
      "text-halo-width": 1.5,
    },
  });

  map.addLayer({
    id: "marker-badges",
    type: "symbol",
    source: MARKER_SOURCE,
    filter: ["all", ["!", ["has", "point_count"]], ["!=", ["get", "badge"], ""]],
    layout: {
      "icon-image": ["concat", "badge-", ["get", "badge"]],
      "icon-offset": [13, -13],
      "icon-allow-overlap": true,
      "text-field": ["get", "badgeText"],
      "text-font": FONT,
      "text-size": 9,
      "text-offset": [1.45, -1.45],
      "text-allow-overlap": true,
      "symbol-sort-key": ["*", -1, ["get", "rank"]],
    },
    paint: {
      // Dark text on the red "both of us" badge (white on the brand red is below AA).
      "text-color": ["case", ["==", ["get", "badge"], "both"], C.background, C.foreground],
    },
  });
}

/** Layers whose features can be clicked. */
export function interactiveLayers(map: MapLibreMap): string[] {
  return ["marker-clusters", "marker-points", "marker-badges"].filter((id) => map.getLayer(id));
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
        rank: f.rank,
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
