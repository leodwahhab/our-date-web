"use client";

import { useId, useState } from "react";
import { AddToDatePanel } from "@/components/dates/add-to-date-panel";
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
  /** For buttons that open a panel: whether it is open. */
  expanded?: boolean;
  /** The id of the panel it opens. */
  controls?: string;
  disabled?: boolean;
  hint?: string;
  onClick?: () => void;
};

/** A square action button with an icon over its label. */
export function ActionButton({
  icon,
  label,
  pressed,
  expanded,
  controls,
  disabled,
  hint,
  onClick,
}: ActionButtonProps) {
  const highlighted = pressed || expanded;
  return (
    <button
      type="button"
      aria-pressed={pressed}
      aria-expanded={expanded}
      aria-controls={controls}
      disabled={disabled}
      title={hint}
      onClick={onClick}
      className={`flex min-h-[4.5rem] flex-col items-center justify-center gap-1 rounded-card px-2 py-2 text-xs font-bold transition-colors duration-150 disabled:cursor-not-allowed disabled:opacity-45 ${
        highlighted ? "bg-highlight text-background" : "bg-raised text-foreground enabled:hover:bg-raised-hover"
      }`}
    >
      <Icon name={icon} size={22} filled={pressed} />
      <span>{label}</span>
      {hint && <span className="sr-only">({hint})</span>}
    </button>
  );
}

/**
 * "I've been here": opens (or closes) the "Log a visit" form, which the sheet renders below the
 * actions (`PlaceVisits` in `@/components/visits/place-visits`). The form calls
 * `ensurePlaceId()` when saving, so the place is only created once a visit is logged.
 */
export function BeenHereAction({
  open,
  formId,
  onToggle,
}: PlaceActionContext & { open: boolean; formId?: string; onToggle: () => void }) {
  return (
    <ActionButton
      icon="footprints"
      label="I've been here"
      expanded={open}
      controls={open ? formId : undefined}
      onClick={onToggle}
    />
  );
}

/**
 * "Add to a date": opens a panel (a full-width row under the actions) to add this place to a
 * planned date or start a new date with it (`AddToDatePanel`). The place is created only then.
 */
export function AddToDateAction(context: PlaceActionContext) {
  const [open, setOpen] = useState(false);
  const panelId = useId();
  return (
    <>
      <ActionButton
        icon="calendar"
        label="Add to a date"
        expanded={open}
        controls={open ? panelId : undefined}
        onClick={() => setOpen((o) => !o)}
      />
      {open && <AddToDatePanel {...context} id={panelId} />}
    </>
  );
}
