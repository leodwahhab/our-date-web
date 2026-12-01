"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { api } from "@/lib/api/client";
import { expectOk, problemCode, unwrap } from "@/lib/api/errors";
import type { components } from "@/lib/api/schema";
import type { PlaceMarkerInput } from "@/lib/map/features";
import { markersQueryKey } from "@/lib/places";

export type Visit = components["schemas"]["VisitResponse"];
export type VisitFields = components["schemas"]["VisitFields"];

/** Error codes from the API (`VisitErrors.java`). */
export const VISIT_ERRORS = {
  visitNotFound: "visit_not_found",
  notVisitOwner: "not_visit_owner",
  partnerRequired: "partner_required",
  invalidVisitDate: "invalid_visit_date",
  visitDateInFuture: "visit_date_in_future",
  placeNotFound: "place_not_found",
} as const;

const MESSAGES: Record<string, string> = {
  [VISIT_ERRORS.visitNotFound]: "This visit isn't here anymore.",
  [VISIT_ERRORS.notVisitOwner]: "Only the person who logged a visit can change it.",
  [VISIT_ERRORS.partnerRequired]:
    "Visits together need a partner in our couple. Invite them first, or save it as yours.",
  [VISIT_ERRORS.invalidVisitDate]: "That date doesn't exist. Let's pick another one.",
  [VISIT_ERRORS.visitDateInFuture]: "That's still ahead of us! Pick a day that already happened.",
  [VISIT_ERRORS.placeNotFound]: "We couldn't find this place anymore.",
};

/** Friendly microcopy for a failed visits request. */
export function visitErrorMessage(error: unknown): string {
  const code = problemCode(error);
  return (code && MESSAGES[code]) || "Something went wrong. Please try again.";
}

/** Every visits query starts with this, so join/leave and visit changes refetch them all. */
export const visitsQueryKey = ["visits"] as const;

export function allVisitsQueryKey() {
  return [...visitsQueryKey, "all"] as const;
}

export function placeVisitsQueryKey(placeId: string) {
  return [...visitsQueryKey, "place", placeId] as const;
}

/** My visits and my partner's joint visits, everywhere (for the map markers). */
export function useVisits() {
  return useQuery({
    queryKey: allVisitsQueryKey(),
    queryFn: async () => (await unwrap(api.GET("/api/visits"))).visits,
  });
}

/** The visits at one place that I may see (mine and my partner's joint ones), newest first. */
export function usePlaceVisits(placeId: string | null) {
  return useQuery({
    queryKey: placeVisitsQueryKey(placeId ?? ""),
    queryFn: async () =>
      (await unwrap(api.GET("/api/visits", { params: { query: { placeId: placeId! } } }))).visits,
    enabled: placeId !== null,
  });
}

/** After any visit change: every visits list and the map markers refetch. */
function useInvalidateVisits() {
  const queryClient = useQueryClient();
  return () =>
    Promise.all([
      queryClient.invalidateQueries({ queryKey: visitsQueryKey }),
      queryClient.invalidateQueries({ queryKey: markersQueryKey }),
    ]);
}

export function useCreateVisit() {
  const invalidate = useInvalidateVisits();
  return useMutation({
    mutationFn: ({ placeId, fields }: { placeId: string; fields: VisitFields }) =>
      unwrap(api.POST("/api/visits", { body: { placeId, ...fields } })),
    onSettled: invalidate,
  });
}

export function useUpdateVisit() {
  const invalidate = useInvalidateVisits();
  return useMutation({
    mutationFn: ({ id, fields }: { id: string; fields: VisitFields }) =>
      unwrap(api.PUT("/api/visits/{id}", { params: { path: { id } }, body: fields })),
    onSettled: invalidate,
  });
}

export function useDeleteVisit() {
  const invalidate = useInvalidateVisits();
  return useMutation({
    mutationFn: (id: string) => expectOk(api.DELETE("/api/visits/{id}", { params: { path: { id } } })),
    onSettled: invalidate,
  });
}

/** How precisely a visit's date is remembered (`visitedOn` is `yyyy`, `yyyy-MM` or `yyyy-MM-dd`). */
export type DatePrecision = "none" | "year" | "month" | "day";

export function visitedOnPrecision(visitedOn: string | undefined | null): DatePrecision {
  if (!visitedOn) return "none";
  if (visitedOn.length === 4) return "year";
  if (visitedOn.length === 7) return "month";
  return "day";
}

/** "2024" -> "2024", "2024-03" -> "March 2024", "2024-03-15" -> "March 15, 2024". */
export function formatVisitedOn(visitedOn: string | undefined | null): string | null {
  if (!visitedOn) return null;
  const [y, m, d] = visitedOn.split("-").map(Number);
  const precision = visitedOnPrecision(visitedOn);
  if (precision === "year") return String(y);
  const date = new Date(Date.UTC(y, (m ?? 1) - 1, d ?? 1));
  return new Intl.DateTimeFormat("en-US", {
    timeZone: "UTC",
    year: "numeric",
    month: "long",
    ...(precision === "day" ? { day: "numeric" } : {}),
  }).format(date);
}

/**
 * Map marker inputs from the visits I can see (`useVisits`): a place is "visited together" if any
 * visit there is joint, and "visited on my own" (dashed outline) if I have a visit there that
 * isn't joint. Only my own visits ever count as solo; a partner's visit is only ever returned when
 * it is joint. Pass the result (plus the dates feature's `planned` inputs) as `extras`.
 */
export function visitMarkerInputs(visits: readonly Visit[]): PlaceMarkerInput[] {
  const byPlace = new Map<string, PlaceMarkerInput>();
  for (const v of visits) {
    const jointVisited = v.joint;
    const soloVisited = v.mine && !v.joint;
    if (!jointVisited && !soloVisited) continue;
    const entry = byPlace.get(v.place.id) ?? { place: v.place };
    if (jointVisited) entry.jointVisited = true;
    if (soloVisited) entry.soloVisited = true;
    byPlace.set(v.place.id, entry);
  }
  return [...byPlace.values()];
}
