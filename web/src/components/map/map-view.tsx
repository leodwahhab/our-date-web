"use client";

import * as maplibregl from "maplibre-gl";
import type { GeoJSONSource, Map as MapLibreMap } from "maplibre-gl";
import "maplibre-gl/dist/maplibre-gl.css";
import { useEffect, useImperativeHandle, useRef, type Ref } from "react";
import type { BoundingBox, LatLon } from "@/lib/map/geo";
import { MAP_STYLE_URL } from "@/lib/map/geo";
import type { MapFeature } from "@/lib/map/features";
import { withBasePath } from "@/lib/routes";
import {
  MARKER_SOURCE,
  ROUTE_SOURCE,
  installMarkerLayers,
  interactiveLayers,
  markerCollection,
  routeCollection,
} from "./marker-layers";

// The worker ships as a separate ES module that MapLibre locates relative to its own file, which
// doesn't survive bundling. Point it at the copy in public/ (scripts/copy-maplibre-worker.mjs).
maplibregl.setWorkerUrl(withBasePath("/maplibre-gl-worker.mjs"));

export type Viewport = { box: BoundingBox; center: LatLon; zoom: number };

/** Imperative controls for the map (via `ref`). */
export type MapViewHandle = {
  /** Animates to a point, zooming in to at least `zoom`. */
  flyTo(point: LatLon, zoom?: number): void;
  /** Moves instantly (e.g. to the browser's location on first load). */
  jumpTo(point: LatLon, zoom?: number): void;
  /** Fits every point in view (e.g. a date's stops). */
  fitPoints(points: LatLon[]): void;
};

export type MapViewProps = {
  ref?: Ref<MapViewHandle>;
  initialCenter: LatLon;
  initialZoom?: number;
  /** Markers, already merged and resolved (see `buildMapFeatures`). */
  features: MapFeature[];
  /** Highlighted marker (`MapFeature.key`). */
  selectedKey?: string | null;
  /** A route to draw as a yellow dashed line (e.g. `useRoute(...).data.path`). */
  route?: LatLon[] | null;
  onSelect?: (feature: MapFeature) => void;
  /** A click on the map that hit no marker (dismisses the sheet). */
  onBackgroundClick?: () => void;
  /** After every move, with the visible area. */
  onViewportChange?: (viewport: Viewport) => void;
};

/**
 * The MapLibre map: dark OSM basemap, markers, an optional route line. Client-only: import it
 * with `next/dynamic` and `ssr: false` (see `MapHome`).
 */
export default function MapView({
  ref,
  initialCenter,
  initialZoom = 14,
  features,
  selectedKey = null,
  route = null,
  onSelect,
  onBackgroundClick,
  onViewportChange,
}: MapViewProps) {
  const container = useRef<HTMLDivElement>(null);
  const mapRef = useRef<MapLibreMap | null>(null);
  const loaded = useRef(false);
  const latest = useRef({ features, selectedKey, route, onSelect, onBackgroundClick, onViewportChange });
  useEffect(() => {
    latest.current = { features, selectedKey, route, onSelect, onBackgroundClick, onViewportChange };
  });

  useEffect(() => {
    if (!container.current) return;
    const map = new maplibregl.Map({
      container: container.current,
      style: MAP_STYLE_URL,
      center: [initialCenter.lon, initialCenter.lat],
      zoom: initialZoom,
      attributionControl: { compact: true },
      cooperativeGestures: false,
    });
    mapRef.current = map;
    map.addControl(new maplibregl.NavigationControl({ showCompass: false }), "bottom-right");

    const emitViewport = () => {
      const b = map.getBounds();
      const c = map.getCenter();
      latest.current.onViewportChange?.({
        box: { south: b.getSouth(), west: b.getWest(), north: b.getNorth(), east: b.getEast() },
        center: { lat: c.lat, lon: c.lng },
        zoom: map.getZoom(),
      });
    };

    map.on("load", () => {
      emitViewport();
      void installMarkerLayers(map).then(() => {
        if (mapRef.current !== map) return; // unmounted meanwhile
        loaded.current = true;
        sync(map, latest.current);
      });
    });
    map.on("moveend", emitViewport);
    map.on("click", (event) => {
      const hits = map.queryRenderedFeatures(event.point, { layers: interactiveLayers(map) });
      const hit = hits[0];
      if (!hit) {
        latest.current.onBackgroundClick?.();
        return;
      }
      if (hit.properties?.cluster) {
        const source = map.getSource<GeoJSONSource>(MARKER_SOURCE);
        const clusterId = hit.properties.cluster_id as number;
        const center = (hit.geometry as GeoJSON.Point).coordinates as [number, number];
        void source?.getClusterExpansionZoom(clusterId).then((zoom) => map.easeTo({ center, zoom }));
        return;
      }
      const key = hit.properties?.key as string | undefined;
      const feature = latest.current.features.find((f) => f.key === key);
      if (feature) latest.current.onSelect?.(feature);
    });
    for (const layer of ["marker-clusters", "marker-points", "marker-badges"]) {
      map.on("mouseenter", layer, () => (map.getCanvas().style.cursor = "pointer"));
      map.on("mouseleave", layer, () => (map.getCanvas().style.cursor = ""));
    }

    return () => {
      loaded.current = false;
      mapRef.current = null;
      map.remove();
    };
    // The map is created once; later prop changes are synced below.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  useEffect(() => {
    const map = mapRef.current;
    if (map && loaded.current) sync(map, { features, selectedKey, route });
  }, [features, selectedKey, route]);

  useImperativeHandle(
    ref,
    () => ({
      flyTo(point, zoom = 15) {
        const map = mapRef.current;
        map?.flyTo({ center: [point.lon, point.lat], zoom: Math.max(map.getZoom(), zoom) });
      },
      jumpTo(point, zoom) {
        mapRef.current?.jumpTo({ center: [point.lon, point.lat], ...(zoom ? { zoom } : {}) });
      },
      fitPoints(points) {
        const map = mapRef.current;
        if (!map || points.length === 0) return;
        const bounds = new maplibregl.LngLatBounds();
        points.forEach((p) => bounds.extend([p.lon, p.lat]));
        map.fitBounds(bounds, { padding: 64, maxZoom: 16 });
      },
    }),
    [],
  );

  return (
    // MapLibre makes its container position: relative, so the sizing lives on a wrapper.
    <div className="absolute inset-0">
      <div
        ref={container}
        role="region"
        aria-label="Map. Use the arrow keys to pan and plus or minus to zoom."
        className="h-full w-full"
      />
    </div>
  );
}

function sync(
  map: MapLibreMap,
  { features, selectedKey, route }: Pick<MapViewProps, "features" | "selectedKey" | "route">,
) {
  map.getSource<GeoJSONSource>(MARKER_SOURCE)?.setData(markerCollection(features, selectedKey ?? null));
  map.getSource<GeoJSONSource>(ROUTE_SOURCE)?.setData(routeCollection(route ?? null));
}
