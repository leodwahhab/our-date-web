"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState } from "react";
import type { PlaceActionContext } from "@/components/map/place-actions";
import {
  dateErrorMessage,
  defaultStart,
  formatDateTime,
  plannedDates,
  useAddDateStop,
  useCreateDate,
  useDates,
} from "@/lib/dates";
import { useRouteModes } from "@/lib/places";
import { datePath } from "@/lib/routes";

type AddToDatePanelProps = PlaceActionContext & { id: string };

/**
 * "Add to a date" (plan-ux flow 4): add this place as the last stop of a planned date, or start a
 * new date with it as the first stop and open the editor. The place is created
 * (`ensurePlaceId()`) only when one of those is chosen.
 */
export function AddToDatePanel({ id, place, placeId, ensurePlaceId }: AddToDatePanelProps) {
  const router = useRouter();
  const dates = useDates();
  const modes = useRouteModes();
  const addStop = useAddDateStop();
  const create = useCreateDate();
  const [added, setAdded] = useState<{ id: string; title: string } | null>(null);
  const [error, setError] = useState<unknown>(null);
  const busy = addStop.isPending || create.isPending;
  const options = plannedDates(dates.data ?? []);

  async function addTo(dateId: string) {
    setError(null);
    setAdded(null);
    try {
      const placeIdNow = await ensurePlaceId();
      const date = await addStop.mutateAsync({ id: dateId, placeId: placeIdNow });
      setAdded({ id: date.id, title: date.title });
    } catch (e) {
      setError(e);
    }
  }

  async function startNew() {
    setError(null);
    try {
      const placeIdNow = await ensurePlaceId();
      const date = await create.mutateAsync({
        title: place.name.slice(0, 120),
        startsAt: defaultStart(),
        travelMode: modes.data?.[0] ?? "WALK",
        stopPlaceIds: [placeIdNow],
      });
      router.push(datePath(date.id));
    } catch (e) {
      setError(e);
    }
  }

  return (
    <section
      id={id}
      aria-label={`Add ${place.name} to a date`}
      className="col-span-full flex flex-col gap-3 rounded-2xl bg-raised p-3"
      aria-busy={busy}
    >
      <h3 className="font-extrabold">Add it to one of our dates</h3>

      {dates.isPending ? (
        <p role="status" className="text-sm text-muted">
          Finding our dates…
        </p>
      ) : dates.isError ? (
        <p role="alert" className="text-sm text-danger-text">
          {dateErrorMessage(dates.error)}
        </p>
      ) : options.length === 0 ? (
        <p className="text-sm text-muted">No planned dates yet. Let&apos;s start one here.</p>
      ) : (
        <ul className="flex flex-col gap-2">
          {options.map((d) => {
            const already = placeId !== null && d.stops.some((s) => s.place.id === placeId);
            return (
              <li key={d.id}>
                <button
                  type="button"
                  disabled={busy}
                  onClick={() => addTo(d.id)}
                  className="flex w-full flex-col items-start rounded-xl bg-surface px-3 py-2 text-left enabled:hover:bg-background disabled:opacity-60"
                >
                  <span className="font-bold">{d.title}</span>
                  <span className="text-xs text-muted">
                    {formatDateTime(d.startsAt)} · {d.stops.length} {d.stops.length === 1 ? "stop" : "stops"}
                    {already ? " · already a stop" : ""}
                  </span>
                </button>
              </li>
            );
          })}
        </ul>
      )}

      <button
        type="button"
        disabled={busy}
        onClick={startNew}
        className="rounded-full bg-brand px-4 py-2 font-extrabold text-background disabled:opacity-60"
      >
        {create.isPending ? "Starting our date…" : "Start a new date here"}
      </button>

      {added && (
        <p role="status" className="text-sm">
          Added to {added.title}.{" "}
          <Link href={datePath(added.id)} className="font-bold text-highlight underline">
            Open our date
          </Link>
        </p>
      )}
      {error !== null && (
        <p role="alert" className="text-sm text-danger-text">
          {dateErrorMessage(error)}
        </p>
      )}
    </section>
  );
}
