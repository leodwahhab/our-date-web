"use client";

import { useId } from "react";
import { dateErrorMessage, useCancelDate, useConfirmDate, type OurDate } from "@/lib/dates";

type ConfirmPromptProps = {
  date: Pick<OurDate, "id" | "startsAt" | "shared" | "stops">;
  /** After an answer, with a line to show. */
  onAnswered?: (message: string) => void;
};

/**
 * "Did this happen?" for a planned date whose time has passed (plan-ux flow 5). Yes: the date is
 * done and a visit is logged at each stop for both of us (only me on a personal date). No: it is
 * cancelled and nothing is logged. Nothing happens until one of us answers.
 */
export function ConfirmPrompt({ date, onAnswered }: ConfirmPromptProps) {
  const confirm = useConfirmDate();
  const cancel = useCancelDate();
  const headingId = useId();
  const busy = confirm.isPending || cancel.isPending;
  const error = confirm.error ?? cancel.error;
  const stops = date.stops.length === 1 ? "our stop" : "each stop";

  return (
    <section aria-labelledby={headingId} className="flex flex-col gap-2 rounded-2xl bg-raised p-3">
      <h4 id={headingId} className="font-extrabold">
        Did this happen?
      </h4>
      <p className="text-sm text-muted">
        {date.shared
          ? `If we went, we'll log a visit at ${stops} for both of us.`
          : `If you went, we'll log a visit at ${stops} for you.`}
      </p>
      <div className="flex flex-wrap gap-2">
        <button
          type="button"
          disabled={busy}
          onClick={() => {
            cancel.reset();
            confirm.mutate(date, {
              onSuccess: () => onAnswered?.("Lovely! Our stops are now on the map as places we've been."),
            });
          }}
          className="rounded-full bg-brand px-4 py-2 text-sm font-extrabold text-background disabled:opacity-60"
        >
          {confirm.isPending ? "Saving…" : "Yes, we went"}
        </button>
        <button
          type="button"
          disabled={busy}
          onClick={() => {
            confirm.reset();
            cancel.mutate(date.id, {
              onSuccess: () => onAnswered?.("Okay, we marked it as not happening. Nothing was logged."),
            });
          }}
          className="rounded-full bg-surface px-4 py-2 text-sm font-bold disabled:opacity-60"
        >
          {cancel.isPending ? "Saving…" : "No, it didn't happen"}
        </button>
      </div>
      {error && (
        <p role="alert" className="text-sm text-danger-text">
          {dateErrorMessage(error)}
        </p>
      )}
    </section>
  );
}
