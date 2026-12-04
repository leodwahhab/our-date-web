"use client";

import dynamic from "next/dynamic";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect, useMemo, useRef, useState } from "react";
import { ConfirmPrompt } from "@/components/dates/confirm-prompt";
import { DateEditor, type DateDraft } from "@/components/dates/date-editor";
import { RouteSummary } from "@/components/dates/route-summary";
import { BottomSheet, type SnapPoint } from "@/components/map/bottom-sheet";
import type { MapViewHandle } from "@/components/map/map-view";
import { SearchPill } from "@/components/map/search-pill";
import {
  MAX_STOPS,
  dateErrorMessage,
  defaultStart,
  fromLocalInput,
  toLocalInput,
  useCreateDate,
  useDate,
  useDeleteDate,
  useUpdateDate,
  type DateFields,
  type OurDate,
  type StopDraft,
} from "@/lib/dates";
import { buildMapFeatures } from "@/lib/map/features";
import { DEFAULT_CENTER, type LatLon } from "@/lib/map/geo";
import { placeErrorMessage, useRoute, useRouteModes, useUpsertPlace, type TravelMode } from "@/lib/places";
import { datePath } from "@/lib/routes";

// MapLibre needs the browser (WebGL, window): never render it on the server.
const MapView = dynamic(() => import("@/components/map/map-view"), {
  ssr: false,
  loading: () => <div className="absolute inset-0 animate-pulse bg-surface" aria-hidden="true" />,
});

let stopKeys = 0;
function stopDraft(place: StopDraft["place"]): StopDraft {
  stopKeys += 1;
  return { key: `stop-${stopKeys}`, place };
}

function draftFrom(date: OurDate): DateDraft {
  return {
    title: date.title,
    startsAt: toLocalInput(date.startsAt),
    travelMode: date.travelMode,
    stops: date.stops.map((s) => stopDraft(s.place)),
    note: date.notes.find((n) => n.mine)?.body ?? "",
  };
}

function emptyDraft(): DateDraft {
  return { title: "", startsAt: toLocalInput(defaultStart()), travelMode: "WALK", stops: [], note: "" };
}

function fieldsFrom(draft: DateDraft): DateFields {
  return {
    title: draft.title.trim(),
    startsAt: fromLocalInput(draft.startsAt)!,
    travelMode: draft.travelMode,
    stopPlaceIds: draft.stops.map((s) => s.place.id),
    note: draft.note.trim() || undefined,
  };
}

/** `/dates/new` and `/dates/view?id=…`: the date editor in the sheet, its stops on the map. */
export function DateScreen({ dateId }: { dateId: string | null }) {
  const date = useDate(dateId);
  if (dateId === null) return <DateEditorScreen date={null} />;
  if (date.isPending) {
    return (
      <main className="flex flex-1 items-center justify-center p-6">
        <p role="status" className="text-muted">
          Opening our date…
        </p>
      </main>
    );
  }
  if (date.isError) {
    return (
      <main className="mx-auto flex w-full max-w-md flex-col gap-4 px-4 py-6">
        <h1 className="text-2xl font-extrabold">Our date</h1>
        <p role="alert" className="text-danger-text">
          {dateErrorMessage(date.error)}
        </p>
        <Link href="/dates" className="self-start rounded-full bg-raised px-4 py-2 font-bold">
          Back to our dates
        </Link>
      </main>
    );
  }
  // Keyed: a different date (or a fresh load after saving elsewhere) starts a fresh draft.
  return <DateEditorScreen key={date.data.id} date={date.data} />;
}

function DateEditorScreen({ date }: { date: OurDate | null }) {
  const router = useRouter();
  const map = useRef<MapViewHandle>(null);
  const modes = useRouteModes();
  const upsert = useUpsertPlace();
  const create = useCreateDate();
  const update = useUpdateDate();
  const remove = useDeleteDate();
  const [snap, setSnap] = useState<SnapPoint>("half");
  const [initialCenter] = useState<LatLon>(() => date?.stops[0]?.place ?? DEFAULT_CENTER);
  const [near, setNear] = useState<LatLon | null>(null);
  const fitted = useRef(false);
  const [message, setMessage] = useState<{ kind: "error" | "info"; text: string } | null>(null);
  const [draft, setDraft] = useState<DateDraft>(() => (date ? draftFrom(date) : emptyDraft()));

  const available: TravelMode[] = modes.data ?? ["WALK", "DRIVE"];
  const points = useMemo(() => draft.stops.map((s) => ({ lat: s.place.lat, lon: s.place.lon })), [draft.stops]);
  // The route through the stops, in order, drawn as the yellow dashed line.
  const route = useRoute(points, draft.travelMode);
  const features = useMemo(
    () =>
      buildMapFeatures({
        marked: [],
        pois: [],
        extras: draft.stops.map((s) => ({ place: s.place, planned: true })),
      }),
    [draft.stops],
  );

  // Show every stop whenever the list changes.
  const pointsKey = points.map((p) => `${p.lat},${p.lon}`).join(";");
  useEffect(() => {
    if (points.length > 0) map.current?.fitPoints(points);
    // pointsKey stands for points.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [pointsKey]);

  function change(next: DateDraft) {
    setMessage(null);
    setDraft(next);
  }

  async function addStop(place: Parameters<typeof upsert.mutateAsync>[0]) {
    setMessage(null);
    if (draft.stops.length >= MAX_STOPS) {
      setMessage({ kind: "error", text: `A date can have up to ${MAX_STOPS} stops.` });
      return;
    }
    try {
      const saved = await upsert.mutateAsync(place);
      setDraft((d) => ({ ...d, stops: [...d.stops, stopDraft(saved)] }));
      setMessage({ kind: "info", text: `Added ${saved.name} as stop ${draft.stops.length + 1}.` });
    } catch (error) {
      setMessage({ kind: "error", text: placeErrorMessage(error) });
    }
  }

  async function save() {
    setMessage(null);
    try {
      if (date) {
        await update.mutateAsync({ id: date.id, fields: fieldsFrom(draft) });
        setMessage({ kind: "info", text: "Saved. We'll both see the changes." });
      } else {
        const created = await create.mutateAsync(fieldsFrom(draft));
        // Next.js keeps this page alive (hidden) after navigating: start fresh next time.
        setDraft(emptyDraft());
        router.replace(datePath(created.id));
      }
    } catch (error) {
      setMessage({ kind: "error", text: dateErrorMessage(error) });
    }
  }

  async function destroy() {
    if (!date) return;
    try {
      await remove.mutateAsync(date.id);
      router.push("/dates");
    } catch (error) {
      setMessage({ kind: "error", text: dateErrorMessage(error) });
    }
  }

  const heading = date ? draft.title || "Our date" : "Plan a date";
  const planned = !date || date.status === "PLANNED";

  return (
    <main className="relative min-h-[28rem] flex-1 overflow-hidden">
      <h1 className="sr-only">{heading}</h1>
      <MapView
        ref={map}
        initialCenter={initialCenter}
        features={features}
        route={points.length >= 2 ? route.data?.path : null}
        onViewportChange={(viewport) => {
          setNear(viewport.center);
          // The map is ready: show every stop once.
          if (!fitted.current && points.length > 0) {
            fitted.current = true;
            map.current?.fitPoints(points);
          }
        }}
      />

      {planned && (
        <div className="pointer-events-none absolute inset-x-0 top-0 z-10 flex flex-col gap-2 p-4 lg:left-[400px] lg:max-w-xl">
          <SearchPill near={near} onPick={addStop} />
        </div>
      )}

      <BottomSheet label={heading} snap={snap} onSnapChange={setSnap} onClose={() => router.push("/dates")}>
        <div className="flex flex-col gap-4">
          <div className="flex items-center justify-between gap-2">
            <h2 className="text-xl font-extrabold">{date ? "Our date" : "Plan a date"}</h2>
            <Link href="/dates" className="rounded-full px-3 py-1.5 text-sm font-bold text-muted hover:bg-raised">
              All our dates
            </Link>
          </div>
          <DateEditor
            draft={draft}
            onChange={change}
            modes={available}
            status={date?.status}
            partnerNotes={date?.notes.filter((n) => !n.mine)}
            saving={create.isPending || update.isPending || upsert.isPending}
            message={message}
            onSave={save}
            onDelete={date ? destroy : undefined}
            deleting={remove.isPending}
            header={
              date?.status === "PLANNED" && date.awaitingConfirmation ? (
                <ConfirmPrompt date={date} onAnswered={(text) => setMessage({ kind: "info", text })} />
              ) : undefined
            }
            stopsFooter={<RouteSummary stops={points} mode={draft.travelMode} route={route} />}
          />
        </div>
      </BottomSheet>
    </main>
  );
}
