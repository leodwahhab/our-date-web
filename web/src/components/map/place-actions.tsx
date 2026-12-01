"use client";

import type { ProviderPlace } from "@/lib/places";
import { Icon, type IconName } from "./icons";

/** What every place-sheet action gets. */
export type PlaceActionContext = {
  /** The place as the provider (or our snapshot) describes it. */
  place: ProviderPlace;
  /** Our place id, once the place exists in our database. */
  placeId: string | null;
  /**
   * Our place id, creating the place first if needed (POST /api/places). Call it from the
   * action's handler, not on render: creating a place is a user interaction.
   */
  ensurePlaceId: () => Promise<string>;
};

type ActionButtonProps = {
  icon: IconName;
  label: string;
  pressed?: boolean;
  disabled?: boolean;
  hint?: string;
  onClick?: () => void;
};

/** A square action button with an icon over its label. */
export function ActionButton({ icon, label, pressed, disabled, hint, onClick }: ActionButtonProps) {
  return (
    <button
      type="button"
      aria-pressed={pressed}
      disabled={disabled}
      title={hint}
      onClick={onClick}
      className={`flex min-h-[4.5rem] flex-col items-center justify-center gap-1 rounded-2xl px-2 py-2 text-xs font-bold transition-colors duration-150 disabled:cursor-not-allowed disabled:opacity-45 ${
        pressed ? "bg-highlight text-background" : "bg-raised text-foreground enabled:hover:bg-[#383b42]"
      }`}
    >
      <Icon name={icon} size={22} filled={pressed} />
      <span>{label}</span>
      {hint && <span className="sr-only">({hint})</span>}
    </button>
  );
}

/**
 * "I've been here". TODO(plan-visits): open the quick-log form (optional past date,
 * with-partner toggle, rating, note), using `ensurePlaceId()` for the visit's place id, then
 * invalidate ["markers"] / the visits query so the visited marker shows.
 */
// eslint-disable-next-line @typescript-eslint/no-unused-vars
export function BeenHereAction(_context: PlaceActionContext) {
  return <ActionButton icon="footprints" label="I've been here" disabled hint="Coming soon" />;
}

/**
 * "Add to a date". TODO(plan-dates): pick a planned date (or start a new one) and add this
 * place as a stop, using `ensurePlaceId()`.
 */
// eslint-disable-next-line @typescript-eslint/no-unused-vars
export function AddToDateAction(_context: PlaceActionContext) {
  return <ActionButton icon="calendar" label="Add to a date" disabled hint="Coming soon" />;
}
