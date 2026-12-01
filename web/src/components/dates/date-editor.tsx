"use client";

import { useId, useState, type ReactNode } from "react";
import { Avatar } from "@/components/avatar";
import {
  MAX_STOPS,
  STATUS_LABELS,
  TRAVEL_MODE_LABELS,
  type DateNote,
  type DateStatus,
  type StopDraft,
} from "@/lib/dates";
import type { TravelMode } from "@/lib/places";
import { StopList } from "./stop-list";

/** What the editor edits. `startsAt` is a `datetime-local` value (local time). */
export type DateDraft = {
  title: string;
  startsAt: string;
  travelMode: TravelMode;
  stops: StopDraft[];
  note: string;
};

type DateEditorProps = {
  draft: DateDraft;
  onChange: (draft: DateDraft) => void;
  /** Travel modes the route provider supports. */
  modes: readonly TravelMode[];
  /** A saved date's status; absent for a new one. */
  status?: DateStatus;
  /** Notes written by my partner (read-only here). */
  partnerNotes?: readonly DateNote[];
  saving?: boolean;
  /** Feedback under the Save button (an error or "Saved"). */
  message?: { kind: "error" | "info"; text: string } | null;
  onSave: () => void;
  /** Shown for saved dates. */
  onDelete?: () => void;
  deleting?: boolean;
  /** Extra content under the stops (e.g. the "Open in Google Maps" link). */
  stopsFooter?: ReactNode;
  /** Extra content at the top (e.g. "Did this happen?"). */
  header?: ReactNode;
};

/** Why a draft can't be saved yet, or null when it can. */
export function draftProblem(draft: DateDraft): string | null {
  if (!draft.title.trim()) return "Give our date a name.";
  if (!draft.startsAt) return "Pick a day and time.";
  if (draft.stops.length === 0) return "Add at least one stop.";
  if (draft.stops.length > MAX_STOPS) return `A date can have up to ${MAX_STOPS} stops.`;
  return null;
}

/** The date editor (plan-ux screen 5): title, time, ordered stops, travel mode and my note. */
export function DateEditor({
  draft,
  onChange,
  modes,
  status,
  partnerNotes = [],
  saving,
  message,
  onSave,
  onDelete,
  deleting,
  stopsFooter,
  header,
}: DateEditorProps) {
  const ids = { title: useId(), when: useId(), note: useId(), problem: useId() };
  const [confirmingDelete, setConfirmingDelete] = useState(false);
  const readOnly = status !== undefined && status !== "PLANNED";
  const problem = draftProblem(draft);
  const set = <K extends keyof DateDraft>(key: K, value: DateDraft[K]) => onChange({ ...draft, [key]: value });
  // Keep the saved mode selectable even if the provider stopped offering it.
  const modeOptions = modes.includes(draft.travelMode) ? modes : [...modes, draft.travelMode];

  return (
    <form
      className="flex flex-col gap-5"
      onSubmit={(e) => {
        e.preventDefault();
        if (!problem && !readOnly) onSave();
      }}
    >
      {header}

      {readOnly && (
        <p className="rounded-2xl bg-raised px-3 py-2 text-sm font-semibold text-muted">
          {STATUS_LABELS[status]}. The plan stays as it was.
        </p>
      )}

      <div className="flex flex-col gap-1.5">
        <label htmlFor={ids.title} className="text-sm font-bold">
          What are we doing?
        </label>
        <input
          id={ids.title}
          value={draft.title}
          maxLength={120}
          readOnly={readOnly}
          placeholder="Friday night out"
          onChange={(e) => set("title", e.target.value)}
          className="rounded-2xl bg-raised px-4 py-3 font-semibold placeholder:text-muted"
        />
      </div>

      <div className="flex flex-col gap-1.5">
        <label htmlFor={ids.when} className="text-sm font-bold">
          When
        </label>
        <input
          id={ids.when}
          type="datetime-local"
          value={draft.startsAt}
          readOnly={readOnly}
          onChange={(e) => set("startsAt", e.target.value)}
          className="rounded-2xl bg-raised px-4 py-3 font-semibold [color-scheme:dark]"
        />
      </div>

      <section aria-labelledby={`${ids.title}-stops`} className="flex flex-col gap-2">
        <h3 id={`${ids.title}-stops`} className="text-sm font-bold">
          Our stops
        </h3>
        {draft.stops.length === 0 ? (
          <p className="rounded-2xl bg-raised px-3 py-3 text-sm text-muted">
            Search for a place above and add it as our first stop.
          </p>
        ) : (
          <StopList stops={draft.stops} onChange={(stops) => set("stops", stops)} disabled={readOnly} />
        )}
        {stopsFooter}
      </section>

      <fieldset className="flex flex-col gap-2">
        <legend className="mb-2 text-sm font-bold">How we get around</legend>
        <div className="flex flex-wrap gap-2">
          {modeOptions.map((mode) => (
            <label
              key={mode}
              className={`cursor-pointer rounded-full px-4 py-2 text-sm font-bold has-[:focus-visible]:outline-2 has-[:focus-visible]:outline-highlight ${
                draft.travelMode === mode ? "bg-highlight text-background" : "bg-raised text-foreground"
              }`}
            >
              <input
                type="radio"
                name="travelMode"
                value={mode}
                checked={draft.travelMode === mode}
                disabled={readOnly}
                onChange={() => set("travelMode", mode)}
                className="sr-only"
              />
              {TRAVEL_MODE_LABELS[mode]}
            </label>
          ))}
        </div>
      </fieldset>

      <div className="flex flex-col gap-1.5">
        <label htmlFor={ids.note} className="text-sm font-bold">
          My note
        </label>
        <textarea
          id={ids.note}
          value={draft.note}
          maxLength={2000}
          rows={3}
          readOnly={readOnly}
          placeholder="Ideas, reservations, what to bring…"
          onChange={(e) => set("note", e.target.value)}
          className="rounded-2xl bg-raised px-4 py-3 placeholder:text-muted"
        />
        <p className="text-xs text-muted">We both see each other&apos;s notes on our dates.</p>
      </div>

      {partnerNotes.length > 0 && (
        <ul aria-label="Notes from my partner" className="flex flex-col gap-2">
          {partnerNotes.map((n) => (
            <li key={n.author.id} className="flex gap-2 rounded-2xl bg-raised px-3 py-2 text-sm">
              <Avatar name={n.author.displayName} avatarUrl={n.author.avatarUrl} size={24} />
              <span>
                <span className="font-bold">{n.author.displayName}: </span>
                <span className="whitespace-pre-line">{n.body}</span>
              </span>
            </li>
          ))}
        </ul>
      )}

      {!readOnly && (
        <div className="flex flex-col gap-2">
          <button
            type="submit"
            disabled={saving || problem !== null}
            aria-describedby={problem ? ids.problem : undefined}
            className="rounded-full bg-brand px-5 py-3 font-extrabold text-background disabled:opacity-50"
          >
            {saving ? "Saving…" : status ? "Save changes" : "Save our date"}
          </button>
          {problem && (
            <p id={ids.problem} className="text-sm text-muted">
              {problem}
            </p>
          )}
        </div>
      )}

      {message && (
        <p
          role={message.kind === "error" ? "alert" : "status"}
          className={`text-sm ${message.kind === "error" ? "text-danger-text" : "text-muted"}`}
        >
          {message.text}
        </p>
      )}

      {onDelete &&
        (confirmingDelete ? (
          <div className="flex flex-col gap-2 rounded-2xl bg-raised p-3">
            <p className="text-sm">
              Delete this date for both of us? Visits we already logged from it stay.
            </p>
            <div className="flex gap-2">
              <button
                type="button"
                disabled={deleting}
                onClick={onDelete}
                className="rounded-full bg-danger px-4 py-2 text-sm font-bold text-white"
              >
                {deleting ? "Deleting…" : "Yes, delete it"}
              </button>
              <button
                type="button"
                onClick={() => setConfirmingDelete(false)}
                className="rounded-full px-4 py-2 text-sm font-bold hover:bg-surface"
              >
                Keep it
              </button>
            </div>
          </div>
        ) : (
          <button
            type="button"
            onClick={() => setConfirmingDelete(true)}
            className="self-start rounded-full px-3 py-2 text-sm font-bold text-danger-text hover:bg-raised"
          >
            Delete this date
          </button>
        ))}
    </form>
  );
}
