import type { TravelMode } from "@/lib/places";
import type { LatLon } from "./geo";

/** Google Maps URLs take at most 9 waypoints between the origin and the destination. */
export const MAX_GOOGLE_WAYPOINTS = 9;

const TRAVEL_MODES: Record<TravelMode, string> = {
  WALK: "walking",
  DRIVE: "driving",
  TRANSIT: "transit",
};

function point({ lat, lon }: LatLon): string {
  const fix = (n: number) => String(Math.round(n * 1e6) / 1e6);
  return `${fix(lat)},${fix(lon)}`;
}

/**
 * "Open in Google Maps": turn-by-turn directions through a date's stops, in order
 * (https://developers.google.com/maps/documentation/urls/get-started#directions-action).
 * One stop: directions from wherever the person is. Two or more: from the first stop to the last,
 * through the ones in between (only the first {@link MAX_GOOGLE_WAYPOINTS} of those). No stops:
 * `null`.
 */
export function googleMapsDirectionsUrl(stops: readonly LatLon[], mode: TravelMode): string | null {
  if (stops.length === 0) return null;
  const params = new URLSearchParams({ api: "1" });
  if (stops.length > 1) params.set("origin", point(stops[0]));
  params.set("destination", point(stops[stops.length - 1]));
  const between = stops.slice(1, -1).slice(0, MAX_GOOGLE_WAYPOINTS);
  if (between.length > 0) params.set("waypoints", between.map(point).join("|"));
  params.set("travelmode", TRAVEL_MODES[mode]);
  return `https://www.google.com/maps/dir/?${params.toString()}`;
}
