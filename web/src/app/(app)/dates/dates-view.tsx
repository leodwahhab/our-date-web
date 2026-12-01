"use client";

import Link from "next/link";
import { useState, type ReactNode } from "react";
import { ConfirmPrompt } from "@/components/dates/confirm-prompt";
import { DateCard } from "@/components/dates/date-card";
import { dateErrorMessage, splitDates, useDates, type OurDate } from "@/lib/dates";

/** The Dates tab (plan-ux screen 6): what to confirm, what's ahead, and what we've done. */
export function DatesView() {
  const dates = useDates();
  const all = dates.data ?? [];
  const { toConfirm, upcoming, past } = splitDates(all);
  const anyShared = all.some((d) => d.shared);
  const [answered, setAnswered] = useState<string | null>(null);

  return (
    <>
      <div className="flex items-center justify-between gap-4">
        <h1 className="text-2xl font-extrabold">Our dates</h1>
        <Link
          href="/dates/new"
          className="rounded-full bg-brand px-4 py-2 font-extrabold text-background hover:brightness-110"
        >
          Plan a date
        </Link>
      </div>

      <p role="status" className={answered ? "rounded-2xl bg-surface px-4 py-3 font-semibold" : "sr-only"}>
        {answered}
      </p>

      {dates.isPending ? (
        <div role="status" aria-label="Loading our dates" className="flex flex-col gap-3">
          {[0, 1, 2].map((i) => (
            <div key={i} className="h-24 animate-pulse rounded-2xl bg-surface" />
          ))}
        </div>
      ) : dates.isError ? (
        <div className="flex flex-col items-start gap-3 rounded-2xl bg-surface p-4">
          <p role="alert" className="text-danger-text">
            {dateErrorMessage(dates.error)}
          </p>
          <button
            type="button"
            onClick={() => dates.refetch()}
            className="rounded-full bg-raised px-4 py-2 font-bold"
          >
            Try again
          </button>
        </div>
      ) : all.length === 0 ? (
        <div className="flex flex-col items-start gap-3 rounded-2xl bg-surface p-5">
          <h2 className="text-lg font-extrabold">No dates yet</h2>
          <p className="text-muted">
            Let&apos;s plan something for us: pick a time, add a few stops, and we&apos;ll draw the route.
          </p>
          <Link href="/dates/new" className="rounded-full bg-brand px-4 py-2 font-extrabold text-background">
            Plan our first date
          </Link>
        </div>
      ) : (
        <>
          <Section
            title="Did this happen?"
            dates={toConfirm}
            anyShared={anyShared}
            extra={(d) => <ConfirmPrompt date={d} onAnswered={setAnswered} />}
          />
          <Section
            title="Coming up"
            dates={upcoming}
            anyShared={anyShared}
            empty="Nothing planned yet. What should we do next?"
          />
          <Section title="Our past dates" dates={past} anyShared={anyShared} />
        </>
      )}
    </>
  );
}

function Section({
  title,
  dates,
  anyShared,
  empty,
  extra,
}: {
  title: string;
  dates: OurDate[];
  anyShared: boolean;
  empty?: string;
  /** Rendered inside each card (e.g. "Did this happen?"). */
  extra?: (date: OurDate) => ReactNode;
}) {
  if (dates.length === 0 && !empty) return null;
  return (
    <section className="flex flex-col gap-3">
      <h2 className="text-lg font-extrabold">{title}</h2>
      {dates.length === 0 ? (
        <p className="text-muted">{empty}</p>
      ) : (
        <ul className="flex flex-col gap-3">
          {dates.map((d) => (
            <li key={d.id}>
              <DateCard date={d} personal={anyShared && !d.shared}>
                {extra?.(d)}
              </DateCard>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}
