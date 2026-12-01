"use client";

import { useId, useState, type FormEvent } from "react";
import {
  visitedOnPrecision,
  visitErrorMessage,
  type DatePrecision,
  type Visit,
  type VisitFields,
} from "@/lib/visits";
import { RatingInput } from "./rating-input";

const MONTHS = [
  "January",
  "February",
  "March",
  "April",
  "May",
  "June",
  "July",
  "August",
  "September",
  "October",
  "November",
  "December",
];

const PRECISIONS: { value: DatePrecision; label: string }[] = [
  { value: "none", label: "No date" },
  { value: "day", label: "A day" },
  { value: "month", label: "A month" },
  { value: "year", label: "A year" },
];

export const NOTE_MAX = 2000;

/** Today in the person's own time zone, as `yyyy-MM-dd`. */
export function localToday(now = new Date()): string {
  const pad = (n: number) => String(n).padStart(2, "0");
  return `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`;
}

type DateState = { precision: DatePrecision; day: string; month: string; year: string };

function initialDate(visitedOn: string | undefined, today: string): DateState {
  const precision = visitedOnPrecision(visitedOn);
  const [y, m] = (visitedOn ?? today).split("-");
  return {
    precision,
    day: precision === "day" ? visitedOn! : today,
    month: String(Number(m ?? today.slice(5, 7))),
    year: y,
  };
}

/** The API's `visitedOn` for the chosen precision, or an error message. */
export function buildVisitedOn(
  date: DateState,
  today: string,
): { visitedOn?: string; error?: string } {
  const future = "That's still ahead of us! Pick a day that already happened.";
  switch (date.precision) {
    case "none":
      return {};
    case "day":
      if (!/^\d{4}-\d{2}-\d{2}$/.test(date.day)) return { error: "Pick the day we went." };
      return date.day > today ? { error: future } : { visitedOn: date.day };
    case "month":
    case "year": {
      if (!/^\d{4}$/.test(date.year)) return { error: "Type the year with 4 digits, like 2024." };
      const visitedOn =
        date.precision === "year" ? date.year : `${date.year}-${date.month.padStart(2, "0")}`;
      return visitedOn > today.slice(0, visitedOn.length) ? { error: future } : { visitedOn };
    }
  }
}

type VisitFormProps = {
  /** The form element id (for `aria-controls` on the button that opens it). */
  id?: string;
  /** The visit being edited; absent when logging a new one. */
  visit?: Visit;
  /** The partner's name when we're a couple of two; absent when solo (no "with partner" toggle). */
  partnerName?: string;
  submitting?: boolean;
  /** A failed save, shown under the form. */
  error?: unknown;
  onSubmit: (fields: VisitFields) => void;
  onCancel: () => void;
};

/** "Log a visit" (plan-ux screen 4): optional past date, with-partner toggle, rating, note. */
export function VisitForm({ id, visit, partnerName, submitting, error, onSubmit, onCancel }: VisitFormProps) {
  const generatedId = useId();
  const ids = { form: id ?? generatedId, day: useId(), month: useId(), year: useId(), note: useId(), hint: useId() };
  const [today] = useState(() => localToday());
  const [date, setDate] = useState<DateState>(() => initialDate(visit?.visitedOn, today));
  const [withPartner, setWithPartner] = useState(visit?.withPartner ?? false);
  const [rating, setRating] = useState<number | null>(visit?.rating ?? null);
  const [note, setNote] = useState(visit?.note ?? "");
  const [dateError, setDateError] = useState<string | null>(null);

  const canWithPartner = partnerName !== undefined;
  const sharedNote = canWithPartner && withPartner;

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const built = buildVisitedOn(date, today);
    if (built.error) {
      setDateError(built.error);
      return;
    }
    setDateError(null);
    const trimmed = note.trim();
    onSubmit({
      visitedOn: built.visitedOn,
      // Solo now: keep what the visit said (an old visit with an ex-partner stays as it was).
      withPartner,
      rating: rating ?? undefined,
      note: trimmed ? trimmed : undefined,
    });
  }

  const input = "h-11 rounded-2xl bg-raised px-3 font-semibold text-foreground";

  return (
    <form
      id={ids.form}
      onSubmit={submit}
      aria-label={visit ? "Edit visit" : "Log a visit"}
      className="flex flex-col gap-5 rounded-2xl bg-surface p-4 shadow-lg shadow-black/30"
    >
      <h3 className="text-lg font-extrabold">{visit ? "Edit our visit" : "Log a visit"}</h3>

      <fieldset className="flex flex-col gap-3" disabled={submitting}>
        <legend className="mb-2 font-semibold">When was it?</legend>
        <div className="flex flex-wrap gap-2">
          {PRECISIONS.map((p) => (
            <label key={p.value} className="cursor-pointer">
              <input
                type="radio"
                name={`${ids.form}-precision`}
                value={p.value}
                checked={date.precision === p.value}
                onChange={() => {
                  setDate((d) => ({ ...d, precision: p.value }));
                  setDateError(null);
                }}
                className="peer sr-only"
              />
              <span className="inline-flex h-9 items-center rounded-full bg-raised px-4 text-sm font-bold text-muted peer-checked:bg-highlight peer-checked:text-background peer-focus-visible:outline-2 peer-focus-visible:outline-offset-2 peer-focus-visible:outline-highlight">
                {p.label}
              </span>
            </label>
          ))}
        </div>

        {date.precision === "none" && (
          <p className="text-sm text-muted">No date is fine. We can add it later.</p>
        )}
        {date.precision === "day" && (
          <div className="flex flex-col gap-1">
            <label htmlFor={ids.day} className="text-sm font-semibold">
              Day
            </label>
            <input
              id={ids.day}
              type="date"
              max={today}
              value={date.day}
              onChange={(e) => setDate((d) => ({ ...d, day: e.target.value }))}
              className={`${input} [color-scheme:dark]`}
            />
          </div>
        )}
        {(date.precision === "month" || date.precision === "year") && (
          <div className="flex gap-2">
            {date.precision === "month" && (
              <div className="flex flex-1 flex-col gap-1">
                <label htmlFor={ids.month} className="text-sm font-semibold">
                  Month
                </label>
                <select
                  id={ids.month}
                  value={date.month}
                  onChange={(e) => setDate((d) => ({ ...d, month: e.target.value }))}
                  className={input}
                >
                  {MONTHS.map((name, i) => (
                    <option key={name} value={String(i + 1)}>
                      {name}
                    </option>
                  ))}
                </select>
              </div>
            )}
            <div className="flex w-28 flex-col gap-1">
              <label htmlFor={ids.year} className="text-sm font-semibold">
                Year
              </label>
              <input
                id={ids.year}
                inputMode="numeric"
                pattern="[0-9]{4}"
                maxLength={4}
                value={date.year}
                onChange={(e) => setDate((d) => ({ ...d, year: e.target.value.replace(/\D/g, "") }))}
                className={input}
              />
            </div>
          </div>
        )}
        {dateError && (
          <p role="alert" className="text-sm text-danger-text">
            {dateError}
          </p>
        )}
      </fieldset>

      {canWithPartner && (
        <label className="flex cursor-pointer items-center justify-between gap-3">
          <span className="font-semibold">With {partnerName}</span>
          <input
            type="checkbox"
            role="switch"
            checked={withPartner}
            disabled={submitting}
            onChange={(e) => setWithPartner(e.target.checked)}
            className="peer sr-only"
          />
          <span
            aria-hidden="true"
            className={`relative h-7 w-12 shrink-0 rounded-full transition-colors duration-150 peer-focus-visible:outline-2 peer-focus-visible:outline-offset-2 peer-focus-visible:outline-highlight ${
              withPartner ? "bg-brand" : "bg-raised"
            }`}
          >
            <span
              className={`absolute top-1 h-5 w-5 rounded-full bg-foreground transition-transform duration-150 ${
                withPartner ? "translate-x-6" : "translate-x-1"
              }`}
            />
          </span>
        </label>
      )}

      <RatingInput value={rating} onChange={setRating} disabled={submitting} />

      <div className="flex flex-col gap-1">
        <label htmlFor={ids.note} className="font-semibold">
          Note <span className="font-normal text-muted">(just for us)</span>
        </label>
        <textarea
          id={ids.note}
          value={note}
          maxLength={NOTE_MAX}
          rows={3}
          disabled={submitting}
          aria-describedby={ids.hint}
          onChange={(e) => setNote(e.target.value)}
          placeholder="What made it special?"
          className="resize-y rounded-2xl bg-raised px-3 py-2 text-foreground"
        />
        <p id={ids.hint} className="text-sm text-muted">
          {sharedNote
            ? `${partnerName} can see this note too.`
            : canWithPartner
              ? `Only you can see this note. Turn on "With ${partnerName}" to share it.`
              : "Only you can see this note. Once your partner joins, notes on visits together are shared with them."}
        </p>
      </div>

      {error !== undefined && error !== null && (
        <p role="alert" className="text-sm text-danger-text">
          {visitErrorMessage(error)}
        </p>
      )}

      <div className="flex gap-2">
        <button
          type="submit"
          disabled={submitting}
          className="h-11 flex-1 rounded-full bg-brand px-5 font-extrabold text-background disabled:opacity-50"
        >
          {submitting ? "Saving…" : visit ? "Save changes" : "Save visit"}
        </button>
        <button
          type="button"
          onClick={onCancel}
          className="h-11 rounded-full bg-raised px-5 font-bold text-foreground"
        >
          Cancel
        </button>
      </div>
    </form>
  );
}
