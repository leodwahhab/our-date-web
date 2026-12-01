"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { api } from "@/lib/api/client";
import { expectOk, problemCode, unwrap } from "@/lib/api/errors";
import type { components } from "@/lib/api/schema";
import type { PlaceMarkerInput } from "@/lib/map/features";
import { markersQueryKey, type Place, type TravelMode } from "@/lib/places";
import { visitsQueryKey } from "@/lib/visits";

export type OurDate = components["schemas"]["DateResponse"];
export type DateFields = components["schemas"]["DateFields"];
export type DateStatus = OurDate["status"];
export type DateNote = components["schemas"]["DateNoteResponse"];

/** The route provider takes at most 25 points (`DateService.MAX_STOPS`). */
export const MAX_STOPS = 25;

/** Error codes from the API (`DateErrors.java`). */
export const DATE_ERRORS = {
  dateNotFound: "date_not_found",
  dateClosed: "date_closed",
  dateNotStarted: "date_not_started",
  dateCancelled: "date_cancelled",
  dateAlreadyDone: "date_already_done",
  tooManyStops: "too_many_stops",
  invalidVisitDate: "invalid_visit_date",
  placeNotFound: "place_not_found",
} as const;

const MESSAGES: Record<string, string> = {
  [DATE_ERRORS.dateNotFound]: "This date isn't here anymore.",
  [DATE_ERRORS.dateClosed]: "This date is already done or cancelled, so its plan can't change.",
  [DATE_ERRORS.dateNotStarted]: "This date is still ahead of us. Ask again once it's happened.",
  [DATE_ERRORS.dateCancelled]: "This date was cancelled.",
  [DATE_ERRORS.dateAlreadyDone]: "We already marked this date as done.",
  [DATE_ERRORS.tooManyStops]: `A date can have up to ${MAX_STOPS} stops.`,
  [DATE_ERRORS.invalidVisitDate]: "That day doesn't match this date.",
  [DATE_ERRORS.placeNotFound]: "We couldn't find one of these places anymore.",
};

/** Friendly microcopy for a failed dates request. */
export function dateErrorMessage(error: unknown): string {
  const code = problemCode(error);
  return (code && MESSAGES[code]) || "Something went wrong. Please try again.";
}

/** Every dates query starts with this, so join/leave and date changes refetch them all. */
export const datesQueryKey = ["dates"] as const;

export function allDatesQueryKey() {
  return [...datesQueryKey, "all"] as const;
}

export function dateQueryKey(id: string) {
  return [...datesQueryKey, "detail", id] as const;
}

/** Every date I can see (mine and our couple's), soonest first. */
export function useDates() {
  return useQuery({
    queryKey: allDatesQueryKey(),
    queryFn: async () => (await unwrap(api.GET("/api/dates"))).dates ?? [],
  });
}

export function useDate(id: string | null) {
  return useQuery({
    queryKey: dateQueryKey(id ?? ""),
    queryFn: () => unwrap(api.GET("/api/dates/{id}", { params: { path: { id: id! } } })),
    enabled: id !== null,
  });
}

/**
 * After any date change: dates, visits (confirming creates some) and the map markers refetch.
 */
function useInvalidateDates() {
  const queryClient = useQueryClient();
  return () =>
    Promise.all([
      queryClient.invalidateQueries({ queryKey: datesQueryKey }),
      queryClient.invalidateQueries({ queryKey: visitsQueryKey }),
      queryClient.invalidateQueries({ queryKey: markersQueryKey }),
    ]);
}

/** Keeps the detail query in step with a mutation's answer, so the editor doesn't flash. */
function useStoreDate() {
  const queryClient = useQueryClient();
  return (date: OurDate) => queryClient.setQueryData(dateQueryKey(date.id), date);
}

export function useCreateDate() {
  const invalidate = useInvalidateDates();
  const store = useStoreDate();
  return useMutation({
    mutationFn: (fields: DateFields) => unwrap(api.POST("/api/dates", { body: fields })),
    onSuccess: store,
    onSettled: invalidate,
  });
}

export function useUpdateDate() {
  const invalidate = useInvalidateDates();
  const store = useStoreDate();
  return useMutation({
    mutationFn: ({ id, fields }: { id: string; fields: DateFields }) =>
      unwrap(api.PUT("/api/dates/{id}", { params: { path: { id } }, body: fields })),
    onSuccess: store,
    onSettled: invalidate,
  });
}

export function useDeleteDate() {
  const invalidate = useInvalidateDates();
  return useMutation({
    mutationFn: (id: string) => expectOk(api.DELETE("/api/dates/{id}", { params: { path: { id } } })),
    onSettled: invalidate,
  });
}

/** "Add to a date": appends a stop to a planned date. */
export function useAddDateStop() {
  const invalidate = useInvalidateDates();
  const store = useStoreDate();
  return useMutation({
    mutationFn: ({ id, placeId }: { id: string; placeId: string }) =>
      unwrap(api.POST("/api/dates/{id}/stops", { params: { path: { id } }, body: { placeId } })),
    onSuccess: store,
    onSettled: invalidate,
  });
}

/** "Yes, we went": done, with a visit at each stop for both of us. */
export function useConfirmDate() {
  const invalidate = useInvalidateDates();
  const store = useStoreDate();
  return useMutation({
    mutationFn: (date: Pick<OurDate, "id" | "startsAt">) =>
      unwrap(
        api.POST("/api/dates/{id}/confirm", {
          params: { path: { id: date.id } },
          body: { visitedOn: localDay(date.startsAt) },
        }),
      ),
    onSuccess: store,
    onSettled: invalidate,
  });
}

/** "It didn't happen": cancelled, no visits. */
export function useCancelDate() {
  const invalidate = useInvalidateDates();
  const store = useStoreDate();
  return useMutation({
    mutationFn: (id: string) => unwrap(api.POST("/api/dates/{id}/cancel", { params: { path: { id } } })),
    onSuccess: store,
    onSettled: invalidate,
  });
}

/** The list screen's sections. */
export type DateSections = {
  /** Planned and already past: "Did this happen?" */
  toConfirm: OurDate[];
  /** Still ahead of us, soonest first. */
  upcoming: OurDate[];
  /** Done or cancelled (and anything else in the past), most recent first. */
  past: OurDate[];
};

export function splitDates(dates: readonly OurDate[], now?: Date): DateSections {
  // Read the clock only when there is something to sort (never while prerendering an empty list).
  const current = dates.length > 0 ? (now ?? new Date()) : null;
  const toConfirm: OurDate[] = [];
  const upcoming: OurDate[] = [];
  const past: OurDate[] = [];
  for (const d of dates) {
    if (d.status === "PLANNED" && (d.awaitingConfirmation || new Date(d.startsAt) <= current!)) toConfirm.push(d);
    else if (d.status === "PLANNED") upcoming.push(d);
    else past.push(d);
  }
  const at = (d: OurDate) => new Date(d.startsAt).getTime();
  toConfirm.sort((a, b) => at(b) - at(a));
  upcoming.sort((a, b) => at(a) - at(b));
  past.sort((a, b) => at(b) - at(a));
  return { toConfirm, upcoming, past };
}

/** Planned dates that can still take a stop ("Add to a date"), soonest first. */
export function plannedDates(dates: readonly OurDate[]): OurDate[] {
  return dates
    .filter((d) => d.status === "PLANNED" && d.stops.length < MAX_STOPS)
    .sort((a, b) => new Date(a.startsAt).getTime() - new Date(b.startsAt).getTime());
}

/**
 * Map marker inputs for the stops of planned dates (`{ place, planned: true }`). Pass them in
 * `extras` with the visits' inputs; the marker precedence puts planned first.
 */
export function plannedMarkerInputs(dates: readonly OurDate[]): PlaceMarkerInput[] {
  const byPlace = new Map<string, PlaceMarkerInput>();
  for (const d of dates) {
    if (d.status !== "PLANNED") continue;
    for (const stop of d.stops) byPlace.set(stop.place.id, { place: stop.place, planned: true });
  }
  return [...byPlace.values()];
}

/** Returns a copy with the item at `from` moved to `to`. */
export function moveItem<T>(items: readonly T[], from: number, to: number): T[] {
  const next = [...items];
  if (from < 0 || from >= next.length || to < 0 || to >= next.length || from === to) return next;
  const [item] = next.splice(from, 1);
  next.splice(to, 0, item);
  return next;
}

function pad(n: number) {
  return String(n).padStart(2, "0");
}

/** The local calendar day of an instant, `yyyy-MM-dd` (the day we tell the API we went). */
export function localDay(iso: string): string {
  const d = new Date(iso);
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
}

/** An instant as a `<input type="datetime-local">` value, in local time. */
export function toLocalInput(iso: string): string {
  const d = new Date(iso);
  return `${localDay(iso)}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

/** A `<input type="datetime-local">` value as an ISO instant, or null when empty / invalid. */
export function fromLocalInput(value: string): string | null {
  if (!value) return null;
  const d = new Date(value);
  return Number.isNaN(d.getTime()) ? null : d.toISOString();
}

/** A new date's default time: tomorrow at 7 pm, local time. */
export function defaultStart(now: Date = new Date()): string {
  const d = new Date(now);
  d.setDate(d.getDate() + 1);
  d.setHours(19, 0, 0, 0);
  return d.toISOString();
}

/** "Fri, Dec 4 · 7:00 PM" in the person's locale settings (English copy). */
export function formatDateTime(iso: string): string {
  const d = new Date(iso);
  const day = new Intl.DateTimeFormat("en-US", { weekday: "short", month: "short", day: "numeric" }).format(d);
  const time = new Intl.DateTimeFormat("en-US", { hour: "numeric", minute: "2-digit" }).format(d);
  return `${day} · ${time}`;
}

export const TRAVEL_MODE_LABELS: Record<TravelMode, string> = {
  WALK: "Walk",
  DRIVE: "Drive",
  TRANSIT: "Transit",
};

export const STATUS_LABELS: Record<DateStatus, string> = {
  PLANNED: "Planned",
  DONE: "We went",
  CANCELLED: "Didn't happen",
};

/** A stop as the editor holds it. */
export type StopDraft = { key: string; place: Place };
