"use client";

import { importLibrary, setOptions } from "@googlemaps/js-api-loader";
import { MarkerClusterer, type Renderer } from "@googlemaps/markerclusterer";
import { useEffect, useImperativeHandle, useRef, useState } from "react";
import { GOOGLE_MAP_ID, GOOGLE_MAPS_API_KEY } from "@/lib/map/basemap";
import type { MapFeature } from "@/lib/map/features";
import type { LatLon } from "@/lib/map/geo";
import { LABEL_MIN_ZOOM, clusterElement, pinElement } from "./google-pins";
import type { MapViewProps } from "./map-view";
import "./google-map-view.css";

const HIGHLIGHT = "#fbbf24";

let configured = false;

/** Loads the Maps JavaScript API once (the first call starts the download). */
async function loadGoogleMaps() {
  if (!configured) {
    setOptions({ key: GOOGLE_MAPS_API_KEY, v: "weekly" });
    configured = true;
  }
  const [maps, marker] = await Promise.all([importLibrary("maps"), importLibrary("marker")]);
  return { maps, marker };
}

type Pin = { marker: google.maps.marker.AdvancedMarkerElement; feature: MapFeature; selected: boolean };

/**
 * The Google map with our own pins: same props and handle as the MapLibre `MapView`, used when a
 * Google Maps browser key is configured (see `@/lib/map/basemap`). Every pin shows its name from
 * zoom {@link LABEL_MIN_ZOOM}; below that, nearby pins are clustered. Google's own place icons are
 * not clickable, so only our pins open the sheet.
 *
 * Billing: one map load per mount (panning and zooming are free). Client-only: import it with
 * `next/dynamic` and `ssr: false`.
 */
export default function GoogleMapView({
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
  const mapRef = useRef<google.maps.Map | null>(null);
  const libs = useRef<Awaited<ReturnType<typeof loadGoogleMaps>> | null>(null);
  const clusterer = useRef<MarkerClusterer | null>(null);
  const pins = useRef(new Map<string, Pin>());
  const routeLine = useRef<google.maps.Polyline | null>(null);
  const [ready, setReady] = useState(false);
  const [failed, setFailed] = useState(false);
  const latest = useRef({ onSelect, onBackgroundClick, onViewportChange });
  useEffect(() => {
    latest.current = { onSelect, onBackgroundClick, onViewportChange };
  });

  useEffect(() => {
    let cancelled = false;
    const listeners: google.maps.MapsEventListener[] = [];
    void loadGoogleMaps()
      .then((loaded) => {
        if (cancelled || !container.current) return;
        libs.current = loaded;
        const map = new loaded.maps.Map(container.current, {
          center: { lat: initialCenter.lat, lng: initialCenter.lon },
          zoom: initialZoom,
          mapId: GOOGLE_MAP_ID,
          colorScheme: "DARK",
          disableDefaultUI: true,
          zoomControl: true,
          clickableIcons: false,
          gestureHandling: "greedy",
        });
        mapRef.current = map;

        const renderer: Renderer = {
          render: ({ count, position }) =>
            new loaded.marker.AdvancedMarkerElement({
              position,
              content: clusterElement(count),
              zIndex: 1000 + count,
            }),
        };
        clusterer.current = new MarkerClusterer({ map, renderer, algorithmOptions: { maxZoom: LABEL_MIN_ZOOM - 1 } });

        const emitViewport = () => {
          const bounds = map.getBounds();
          const center = map.getCenter();
          if (!bounds || !center) return;
          const ne = bounds.getNorthEast();
          const sw = bounds.getSouthWest();
          latest.current.onViewportChange?.({
            box: { south: sw.lat(), west: sw.lng(), north: ne.lat(), east: ne.lng() },
            center: { lat: center.lat(), lon: center.lng() },
            zoom: map.getZoom() ?? initialZoom,
          });
        };
        // "idle" fires once the map stops moving: one POI request per pause, not per frame.
        listeners.push(map.addListener("idle", emitViewport));
        listeners.push(map.addListener("click", () => latest.current.onBackgroundClick?.()));
        listeners.push(
          map.addListener("zoom_changed", () => {
            container.current?.toggleAttribute("data-labels", (map.getZoom() ?? 0) >= LABEL_MIN_ZOOM);
          }),
        );
        container.current.toggleAttribute("data-labels", initialZoom >= LABEL_MIN_ZOOM);
        setReady(true);
      })
      .catch(() => {
        if (!cancelled) setFailed(true);
      });

    const ownPins = pins.current;
    return () => {
      cancelled = true;
      listeners.forEach((l) => l.remove());
      clusterer.current?.clearMarkers();
      clusterer.current = null;
      routeLine.current?.setMap(null);
      routeLine.current = null;
      ownPins.clear();
      mapRef.current = null;
    };
    // The map is created once; later prop changes are synced below.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  // Markers: add new ones, drop gone ones, rebuild the ones whose look changed.
  useEffect(() => {
    const map = mapRef.current;
    const loaded = libs.current;
    const cluster = clusterer.current;
    if (!ready || !map || !loaded || !cluster) return;
    const current = pins.current;
    const wanted = new Map(features.map((f) => [f.key, f]));
    const removed: google.maps.marker.AdvancedMarkerElement[] = [];
    const added: google.maps.marker.AdvancedMarkerElement[] = [];

    for (const [key, pin] of current) {
      const next = wanted.get(key);
      const selected = key === selectedKey;
      if (!next || !samePin(pin.feature, next) || pin.selected !== selected) {
        removed.push(pin.marker);
        current.delete(key);
      }
    }
    for (const feature of features) {
      if (current.has(feature.key)) continue;
      const selected = feature.key === selectedKey;
      const marker = new loaded.marker.AdvancedMarkerElement({
        position: { lat: feature.lat, lng: feature.lon },
        content: pinElement(feature, selected),
        title: feature.name,
        gmpClickable: true,
        // Lower rank draws on top; the selected pin above everything.
        zIndex: selected ? 10_000 : 1000 - feature.rank,
      });
      marker.addEventListener("gmp-click", () => {
        const pin = current.get(feature.key);
        if (pin) latest.current.onSelect?.(pin.feature);
      });
      current.set(feature.key, { marker, feature, selected });
      added.push(marker);
    }
    if (removed.length) cluster.removeMarkers(removed, true);
    if (added.length) cluster.addMarkers(added, true);
    if (removed.length || added.length) cluster.render();
  }, [ready, features, selectedKey]);

  useEffect(() => {
    const map = mapRef.current;
    const loaded = libs.current;
    if (!ready || !map || !loaded) return;
    routeLine.current?.setMap(null);
    routeLine.current = null;
    if (route && route.length >= 2) {
      routeLine.current = new loaded.maps.Polyline({
        map,
        path: route.map((p) => ({ lat: p.lat, lng: p.lon })),
        strokeOpacity: 0,
        icons: [
          {
            icon: { path: "M 0,-1 0,1", strokeOpacity: 1, strokeColor: HIGHLIGHT, strokeWeight: 4, scale: 2 },
            offset: "0",
            repeat: "14px",
          },
        ],
      });
    }
  }, [ready, route]);

  useImperativeHandle(
    ref,
    () => ({
      flyTo(point: LatLon, zoom = 15) {
        const map = mapRef.current;
        if (!map) return;
        map.panTo({ lat: point.lat, lng: point.lon });
        if ((map.getZoom() ?? 0) < zoom) map.setZoom(zoom);
      },
      jumpTo(point: LatLon, zoom?: number) {
        const map = mapRef.current;
        if (!map) return;
        map.setCenter({ lat: point.lat, lng: point.lon });
        if (zoom) map.setZoom(zoom);
      },
      fitPoints(points: LatLon[]) {
        const map = mapRef.current;
        if (!map || points.length === 0) return;
        const bounds = new google.maps.LatLngBounds();
        points.forEach((p) => bounds.extend({ lat: p.lat, lng: p.lon }));
        map.fitBounds(bounds, 64);
        google.maps.event.addListenerOnce(map, "idle", () => {
          if ((map.getZoom() ?? 0) > 16) map.setZoom(16);
        });
      },
    }),
    [],
  );

  return (
    <div className="absolute inset-0">
      <div
        ref={container}
        role="region"
        aria-label="Map. Use the arrow keys to pan and plus or minus to zoom."
        className="od-google-map h-full w-full"
      />
      {failed && (
        <p role="alert" className="absolute inset-x-4 top-1/2 text-center text-sm font-semibold text-muted">
          We couldn&apos;t load the map. Check your connection and reload the page.
        </p>
      )}
    </div>
  );
}

function samePin(a: MapFeature, b: MapFeature) {
  return (
    a.name === b.name &&
    a.lat === b.lat &&
    a.lon === b.lon &&
    a.kind === b.kind &&
    a.category === b.category &&
    a.badge === b.badge &&
    a.badgeText === b.badgeText
  );
}
