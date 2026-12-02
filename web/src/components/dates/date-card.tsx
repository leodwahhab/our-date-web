"use client";

import Link from "next/link";
import type { ReactNode } from "react";
import { Icon } from "@/components/map/icons";
import { STATUS_LABELS, TRAVEL_MODE_LABELS, formatDateTime, type OurDate } from "@/lib/dates";
import { datePath } from "@/lib/routes";

type DateCardProps = {
  date: OurDate;
  /** Tag it as a personal date (one only I can see). */
  personal?: boolean;
  /** Extra content under the summary (e.g. "Did this happen?"). */
  children?: ReactNode;
};

/** A date in the list: title, when, the route's stops and its status. */
export function DateCard({ date, personal, children }: DateCardProps) {
  const stops = date.stops.map((s) => s.place.name);
  return (
    <article className="flex flex-col gap-3 rounded-2xl bg-surface p-4 shadow-md shadow-black/20">
      <div className="flex items-start gap-3">
        <span
          aria-hidden="true"
          className={`mt-0.5 flex h-10 w-10 shrink-0 items-center justify-center rounded-full ${
            date.status === "DONE" ? "bg-brand text-background" : "bg-raised text-brand"
          }`}
        >
          <Icon name={date.status === "DONE" ? "check" : "calendar"} size={20} />
        </span>
        <div className="min-w-0 flex-1">
          <h3 className="text-lg leading-tight font-extrabold">
            <Link href={datePath(date.id)} className="hover:underline">
              {date.title}
            </Link>
          </h3>
          <p className="text-sm text-muted">
            <time dateTime={date.startsAt}>{formatDateTime(date.startsAt)}</time> ·{" "}
            {TRAVEL_MODE_LABELS[date.travelMode]}
          </p>
          {stops.length > 0 && (
            <p className="mt-1 truncate text-sm">
              <span className="sr-only">Stops: </span>
              {stops.join(" → ")}
            </p>
          )}
        </div>
        <div className="flex shrink-0 flex-col items-end gap-1">
          {date.status !== "PLANNED" && (
            <span className="rounded-full bg-raised px-2 py-0.5 text-xs font-bold text-muted">
              {STATUS_LABELS[date.status]}
            </span>
          )}
          {personal && (
            <span className="rounded-full bg-raised px-2 py-0.5 text-xs font-bold text-muted">Just mine</span>
          )}
        </div>
      </div>
      {children}
    </article>
  );
}
