"use client";

import dynamic from "next/dynamic";
import { useEffect, useMemo, useRef, useState } from "react";
import { BottomSheet, type SnapPoint } from "@/components/map/bottom-sheet";
import { CategoryChips } from "@/components/map/category-chips";
import type { MapViewHandle, Viewport } from "@/components/map/map-view";
import { PlaceSheetContent, type PlaceSelection } from "@/components/map/place-sheet";
import { MapLegend } from "@/components/map/map-legend";
import { SearchPill } from "@/components/map/search-pill";
import {
  buildMapFeatures,
  featureToProviderPlace,
  partnerInitials,
  type MapFeature,
  type MarkerKind,
} from "@/lib/map/features";
import { MARKER_PRECEDENCE } from "@/lib/map/precedence";
import { BASEMAP } from "@/lib/map/basemap";
import { DEFAULT_CENTER, isAreaTooLarge, type LatLon } from "@/lib/map/geo";
import {
  CATEGORIES,
  placeErrorMessage,
  providerKey,
  useMarkers,
  usePois,
  type PlaceCategory,
  type ProviderPlace,
} from "@/lib/places";
import { plannedMarkerInputs, useDates } from "@/lib/dates";
import { useVisits, visitMarkerInputs } from "@/lib/visits";
import { Welcome } from "./welcome";

// Both maps need the browser (WebGL, window): never render them on the server. The Google map is
// used when a Google Maps browser key is configured (`@/lib/map/basemap`), MapLibre otherwise.
const MapView = dynamic(
  () =>
    BASEMAP === "GOOGLE"
      ? import("@/components/map/google-map-view")
      : import("@/components/map/map-view"),
  {
    ssr: false,
    loading: () => <div className="absolute inset-0 animate-pulse bg-surface" aria-hidden="true" />,
  },
);

/**
 * Where the map opens: the browser's location if the person allows it (used only to centre the
 * map, never sent to our API or stored), otherwise the configured default city.
 */
function useBrowserLocation(onLocated: (point: LatLon) => void) {
  const callback = useRef(onLocated);
  useEffect(() => {
    callback.current = onLocated;
  });
  useEffect(() => {
    if (typeof navigator === "undefined" || !navigator.geolocation) return;
    navigator.geolocation.getCurrentPosition(
      (pos) => callback.current({ lat: pos.coords.latitude, lon: pos.coords.longitude }),
      () => {
        // Denied or unavailable: stay on the default city.
      },
      { maximumAge: 5 * 60_000, timeout: 10_000 },
    );
  }, []);
}

/** The home screen: our map, search, category chips and the place sheet. */
export function MapHome() {
  const map = useRef<MapViewHandle>(null);
  const [initialCenter, setInitialCenter] = useState<LatLon>(DEFAULT_CENTER);
  const [viewport, setViewport] = useState<Viewport | null>(null);
  const [category, setCategory] = useState<PlaceCategory | null>(null);
  const [selection, setSelection] = useState<PlaceSelection | null>(null);
  const [snap, setSnap] = useState<SnapPoint>("half");
  const [visible, setVisible] = useState<ReadonlySet<MarkerKind>>(() => new Set(MARKER_PRECEDENCE));

  useBrowserLocation((point) => {
    if (map.current) map.current.jumpTo(point);
    else setInitialCenter(point);
  });

  const markers = useMarkers();
  const visits = useVisits();
  const dates = useDates();
  // Visited places and the stops of our planned dates; the precedence rules pick each marker.
  const extras = useMemo(
    () => [...visitMarkerInputs(visits.data ?? []), ...plannedMarkerInputs(dates.data ?? [])],
    [visits.data, dates.data],
  );
  const tooLarge = viewport !== null && isAreaTooLarge(viewport.box);
  const pois = usePois(category && !tooLarge ? (viewport?.box ?? null) : null, category);
  const poiList = Array.isArray(pois.data) ? pois.data : [];

  const features = useMemo(
    () =>
      buildMapFeatures({
        marked: markers.data?.places ?? [],
        partner: markers.data?.partner,
        pois: poiList,
        extras,
        visible,
      }),
    // poiList is derived from pois.data.
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [markers.data, pois.data, extras, visible],
  );

  function open(place: ProviderPlace, placeId?: string) {
    const known =
      placeId ??
      markers.data?.places.find((m) => providerKey(m.place) === providerKey(place))?.place.id ??
      extras.find((x) => providerKey(x.place) === providerKey(place))?.place.id;
    setSelection({ place, placeId: known ?? null });
    setSnap("half");
  }

  const selectedKey = selection ? providerKey(selection.place) : null;
  const categoryLabel = CATEGORIES.find((c) => c.value === category)?.label.toLowerCase();
  const poiStatus = !category
    ? null
    : tooLarge || pois.data === "zoom-in"
      ? "Zoom in to see places here."
      : pois.isError
        ? placeErrorMessage(pois.error)
        : pois.isFetching && poiList.length === 0
          ? `Finding ${categoryLabel}…`
          : pois.isSuccess && poiList.length === 0
            ? `No ${categoryLabel} in this area yet.`
            : null;
  const status =
    poiStatus ?? (markers.isError ? "We couldn't load our places. We'll try again in a moment." : null);

  return (
    <main className="relative min-h-[28rem] flex-1 overflow-hidden">
      <h1 className="sr-only">OurDate</h1>
      <MapView
        ref={map}
        initialCenter={initialCenter}
        features={features}
        selectedKey={selectedKey}
        onSelect={(f: MapFeature) => open(featureToProviderPlace(f), f.placeId)}
        onBackgroundClick={() => setSelection(null)}
        onViewportChange={setViewport}
      />

      <div
        className={`pointer-events-none absolute inset-x-0 top-0 z-10 flex flex-col gap-2 p-4 ${
          selection ? "lg:left-[400px]" : ""
        } lg:max-w-xl`}
      >
        <SearchPill
          near={viewport?.center ?? null}
          onPick={(place) => {
            map.current?.flyTo({ lat: place.lat, lon: place.lon }, 16);
            open(place);
          }}
        />
        <CategoryChips active={category} onChange={setCategory} />
        <div className="flex justify-end">
          <MapLegend
            visible={visible}
            partnerInitials={partnerInitials(markers.data?.partner)}
            onToggle={(kind, on) =>
              setVisible((current) => {
                const next = new Set(current);
                if (on) next.add(kind);
                else next.delete(kind);
                return next;
              })
            }
          />
        </div>
        {status && (
          <p
            role="status"
            className="pointer-events-auto self-start rounded-full bg-surface/95 px-3 py-1.5 text-sm font-semibold text-muted shadow-soft"
          >
            {status}
          </p>
        )}
      </div>

      {!selection && (
        <div className="pointer-events-none absolute inset-x-4 top-40 z-10 flex justify-center">
          <div className="pointer-events-auto w-full max-w-md">
            <Welcome />
          </div>
        </div>
      )}

      {selection && (
        <BottomSheet
          label={selection.place.name}
          snap={snap}
          onSnapChange={setSnap}
          onClose={() => setSelection(null)}
        >
          <PlaceSheetContent
            key={selectedKey}
            selection={selection}
            onPlaceId={(placeId) =>
              setSelection((s) => (s && providerKey(s.place) === selectedKey ? { ...s, placeId } : s))
            }
          />
        </BottomSheet>
      )}
    </main>
  );
}
