"use client";

import { googleMapsDirectionsUrl } from "@/lib/map/google-maps";
import type { LatLon } from "@/lib/map/geo";
import { placeErrorMessage, type Route, type TravelMode } from "@/lib/places";

/** "850 m", "2.4 km". */
export function formatDistance(meters: number): string {
  if (meters < 1000) return `${Math.max(10, Math.round(meters / 10) * 10)} m`;
  return `${(meters / 1000).toFixed(meters < 10_000 ? 1 : 0)} km`;
}

/** "12 min", "1 h 5 min". */
export function formatDuration(seconds: number): string {
  const minutes = Math.max(1, Math.round(seconds / 60));
  if (minutes < 60) return `${minutes} min`;
  const hours = Math.floor(minutes / 60);
  const rest = minutes % 60;
  return rest === 0 ? `${hours} h` : `${hours} h ${rest} min`;
}

const MODE_WORDS: Record<TravelMode, string> = { WALK: "walking", DRIVE: "driving", TRANSIT: "by transit" };

type RouteSummaryProps = {
  stops: readonly LatLon[];
  mode: TravelMode;
  route: { data?: Route; isFetching: boolean; isError: boolean; error: unknown };
};

/**
 * Under the stops: how long the route takes (drawn on the map as the yellow dashed line) and
 * "Open in Google Maps" for turn-by-turn directions.
 */
export function RouteSummary({ stops, mode, route }: RouteSummaryProps) {
  const url = googleMapsDirectionsUrl(stops, mode);
  if (!url) return null;
  return (
    <div className="flex flex-wrap items-center justify-between gap-2">
      <p role="status" className="text-sm text-muted">
        {stops.length < 2
          ? "Add another stop to see our route."
          : route.isError
            ? placeErrorMessage(route.error)
            : route.data
              ? `About ${formatDuration(route.data.durationSeconds)} ${MODE_WORDS[mode]} · ${formatDistance(route.data.distanceMeters)}`
              : route.isFetching
                ? "Drawing our route…"
                : null}
      </p>
      <a
        href={url}
        target="_blank"
        rel="noopener noreferrer"
        className="rounded-full bg-raised px-3 py-1.5 text-sm font-bold text-highlight hover:bg-surface"
      >
        Open in Google Maps
        <span className="sr-only"> (opens in a new tab)</span>
      </a>
    </div>
  );
}
