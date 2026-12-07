"use client";

import {
  useMutation,
  useQuery,
  useQueryClient,
} from "@tanstack/react-query";
import { api } from "@/lib/api/client";
import { problemCode, unwrap } from "@/lib/api/errors";
import type { components } from "@/lib/api/schema";
import { BASEMAP, type Basemap } from "@/lib/map/basemap";
import { roundBox, type BoundingBox, type LatLon } from "@/lib/map/geo";

export type ProviderPlace = components["schemas"]["ProviderPlaceResponse"];
export type Place = components["schemas"]["PlaceResponse"];
export type PlaceDetail = components["schemas"]["PlaceDetailResponse"];
export type PlaceInfo = components["schemas"]["PlaceInfoResponse"];
export type PlaceFlags = components["schemas"]["PlaceFlagsResponse"];
export type MapMarker = components["schemas"]["MapMarkerResponse"];
export type MapMarkers = components["schemas"]["MapMarkersResponse"];
export type PlacePartner = components["schemas"]["PlacePartnerResponse"];
export type PlaceCategory = ProviderPlace["category"];
export type TravelMode = components["schemas"]["RouteRequest"]["mode"];
export type Route = components["schemas"]["RouteResponse"];

/** Error codes from the API (`PlaceErrors.java`). */
export const PLACE_ERRORS = {
  invalidArea: "invalid_area",
  areaTooLarge: "area_too_large",
  unsupportedCategory: "unsupported_category",
  placesUnavailable: "places_unavailable",
  routeModeUnsupported: "route_mode_unsupported",
  routeNotFound: "route_not_found",
  placeNotFound: "place_not_found",
  invalidPlace: "invalid_place",
} as const;

const MESSAGES: Record<string, string> = {
  [PLACE_ERRORS.areaTooLarge]: "Zoom in a little to see places here.",
  [PLACE_ERRORS.placesUnavailable]:
    "The map data service is taking a breather. Let's try again in a moment.",
  [PLACE_ERRORS.routeModeUnsupported]: "That way of getting there isn't available yet.",
  [PLACE_ERRORS.routeNotFound]: "We couldn't find a route between these places.",
  [PLACE_ERRORS.placeNotFound]: "We couldn't find this place anymore.",
};

/** Friendly microcopy for a failed places request. */
export function placeErrorMessage(error: unknown): string {
  const code = problemCode(error);
  return (code && MESSAGES[code]) || "Something went wrong. Please try again.";
}

/** The map's category chips, in order. */
export const CATEGORIES: { value: Exclude<PlaceCategory, "OTHER">; label: string }[] = [
  { value: "RESTAURANT", label: "Restaurants" },
  { value: "BAR", label: "Bars" },
  { value: "CAFE", label: "Cafes" },
  { value: "CLUB", label: "Clubs" },
  { value: "PARK", label: "Parks" },
  { value: "THEATER", label: "Theaters" },
  { value: "CINEMA", label: "Cinemas" },
  { value: "MUSEUM", label: "Museums" },
];

const CATEGORY_NAMES: Record<PlaceCategory, string> = {
  RESTAURANT: "Restaurant",
  BAR: "Bar",
  CAFE: "Cafe",
  CLUB: "Club",
  PARK: "Park",
  THEATER: "Theater",
  CINEMA: "Cinema",
  MUSEUM: "Museum",
  OTHER: "Place",
};

/** Singular label for a place's category ("Cafe"). */
export function categoryName(category: PlaceCategory): string {
  return CATEGORY_NAMES[category];
}

/** `osm:N123`: identifies a provider place before (and after) it becomes one of ours. */
export function providerKey(place: { provider: string; providerId: string }): string {
  return `${place.provider}:${place.providerId}`;
}

export const placesQueryKey = ["places"] as const;
export const markersQueryKey = ["markers"] as const;

export function placeQueryKey(id: string) {
  return [...placesQueryKey, "detail", id] as const;
}

/** Autocomplete. `near` is the centre of the visible map (never the user's own location). */
export function usePlaceSearch(query: string, near: LatLon | null) {
  const q = query.trim();
  const bias = near ? { lat: round(near.lat, 2), lon: round(near.lon, 2) } : null;
  return useQuery({
    queryKey: [...placesQueryKey, "search", q, bias?.lat ?? null, bias?.lon ?? null],
    queryFn: async () =>
      (
        await unwrap(
          api.GET("/api/places/search", {
            params: { query: { q, ...(bias ?? {}) } },
          }),
        )
      ).results,
    enabled: q.length >= 2,
    staleTime: 5 * 60_000,
  });
}

/**
 * POIs of one category in the visible map area. The box is rounded outward so small pans reuse
 * the query. Resolves to `"zoom-in"` when the area is too large.
 *
 * `basemap` tells the API which map is shown: only the Google map may get Google places. Answers
 * stay in this tab's memory for the session, so panning back over an area costs nothing.
 */
export function usePois(
  box: BoundingBox | null,
  category: PlaceCategory | null,
  basemap: Basemap = BASEMAP,
) {
  const rounded = box ? roundBox(box) : null;
  return useQuery({
    queryKey: [...placesQueryKey, "pois", category, rounded, basemap],
    queryFn: async (): Promise<ProviderPlace[] | "zoom-in"> => {
      try {
        const result = await unwrap(
          api.GET("/api/places/pois", {
            params: { query: { ...rounded!, category: category!, basemap } },
          }),
        );
        return result.pois;
      } catch (error) {
        if (problemCode(error) === PLACE_ERRORS.areaTooLarge) return "zoom-in";
        throw error;
      }
    },
    enabled: rounded !== null && category !== null,
    staleTime: 30 * 60_000,
    placeholderData: (previous, previousQuery) =>
      previousQuery?.queryKey[2] === category ? previous : undefined,
  });
}

/**
 * Rating, a photo, website, phone and hours, looked up live when a place is opened. Only for Google
 * places (OpenStreetMap ones have no ratings or photos), and fetched once per place per session:
 * Google charges per lookup and its terms don't allow keeping the answer.
 */
export function usePlaceInfo(place: { provider: string; providerId: string } | null) {
  const enabled = place?.provider === "google";
  return useQuery({
    queryKey: [...placesQueryKey, "info", place?.provider ?? null, place?.providerId ?? null],
    queryFn: () =>
      unwrap(
        api.GET("/api/places/info", {
          params: { query: { provider: place!.provider, providerId: place!.providerId } },
        }),
      ),
    enabled,
    staleTime: Infinity,
    gcTime: 30 * 60_000,
    retry: false,
  });
}

/** A place with my flags and my partner's. */
export function usePlace(id: string | null) {
  return useQuery({
    queryKey: placeQueryKey(id ?? ""),
    queryFn: () => unwrap(api.GET("/api/places/{id}", { params: { path: { id: id! } } })),
    enabled: id !== null,
  });
}

/** My and my partner's favorite / want-to-go places. */
export function useMarkers() {
  return useQuery({
    queryKey: markersQueryKey,
    queryFn: () => unwrap(api.GET("/api/markers")),
  });
}

/** Our place id for a provider place, creating the place on first use (idempotent). */
export function useUpsertPlace() {
  return useMutation({
    mutationFn: (place: ProviderPlace) =>
      unwrap(
        api.POST("/api/places", {
          body: {
            provider: place.provider,
            providerId: place.providerId,
            name: place.name,
            lat: place.lat,
            lon: place.lon,
            category: place.category,
            address: place.address,
          },
        }),
      ),
  });
}

export type FlagChange = { favorite?: boolean; wantToGo?: boolean };

/** Sets my flags on a place; the map markers update right away and then refetch. */
export function useSetPlaceFlags() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, change }: { id: string; change: FlagChange }) =>
      unwrap(api.PUT("/api/places/{id}/flags", { params: { path: { id } }, body: change })),
    onMutate: async ({ id, change }) => {
      await queryClient.cancelQueries({ queryKey: markersQueryKey });
      const previous = queryClient.getQueryData<MapMarkers>(markersQueryKey);
      if (previous) {
        queryClient.setQueryData<MapMarkers>(markersQueryKey, {
          ...previous,
          places: previous.places.map((m) =>
            m.place.id === id ? { ...m, mine: { ...m.mine, ...change } } : m,
          ),
        });
      }
      return { previous };
    },
    onError: (_error, _vars, context) => {
      if (context?.previous) queryClient.setQueryData(markersQueryKey, context.previous);
    },
    onSuccess: (detail) => {
      queryClient.setQueryData(placeQueryKey(detail.place.id), detail);
    },
    onSettled: () => queryClient.invalidateQueries({ queryKey: markersQueryKey }),
  });
}

/** Travel modes the route provider supports (e.g. WALK, DRIVE; TRANSIT only if available). */
export function useRouteModes() {
  return useQuery({
    queryKey: ["routes", "modes"],
    queryFn: async () => (await unwrap(api.GET("/api/routes/modes"))).modes,
    staleTime: Infinity,
  });
}

/** The route through ordered stops, for drawing with `MapView`'s `route` prop. */
export function useRoute(points: LatLon[], mode: TravelMode | null) {
  return useQuery({
    queryKey: ["routes", mode, points.map((p) => [round(p.lat, 5), round(p.lon, 5)])],
    queryFn: () => unwrap(api.POST("/api/routes", { body: { points, mode: mode! } })),
    enabled: mode !== null && points.length >= 2,
    staleTime: 60 * 60_000,
  });
}

function round(value: number, digits: number) {
  const f = 10 ** digits;
  return Math.round(value * f) / f;
}
