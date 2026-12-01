"use client";

import { useId, useRef, useState } from "react";
import type { MarkerKind } from "@/lib/map/features";
import { MARKER_PRECEDENCE } from "@/lib/map/precedence";
import { Icon } from "./icons";
import { badgeArtUrl, markerArtUrl } from "./marker-images";

export const MARKER_LABELS: Record<MarkerKind, { label: string; who: string }> = {
  planned: { label: "Planned date stop", who: "Both of us" },
  jointVisited: { label: "Visited together", who: "Both of us" },
  favorite: { label: "Favorite", who: "You and your partner" },
  wantToGo: { label: "Want to go", who: "You and your partner" },
  soloVisited: { label: "Visited on my own", who: "Only you" },
  plain: { label: "Places", who: "From the category chips" },
};

type MapLegendProps = {
  visible: ReadonlySet<MarkerKind>;
  onToggle: (kind: MarkerKind, on: boolean) => void;
  /** The partner's initials, to explain the badge. Absent when solo. */
  partnerInitials?: string;
};

/** The legend and a show/hide toggle per marker type. */
export function MapLegend({ visible, onToggle, partnerInitials }: MapLegendProps) {
  const [open, setOpen] = useState(false);
  const panelId = useId();
  const button = useRef<HTMLButtonElement>(null);

  return (
    <div
      className="pointer-events-auto relative"
      onKeyDown={(e) => {
        if (e.key === "Escape" && open) {
          e.stopPropagation();
          setOpen(false);
          button.current?.focus();
        }
      }}
    >
      <button
        ref={button}
        type="button"
        aria-label="Legend and layers"
        aria-expanded={open}
        aria-controls={panelId}
        onClick={() => setOpen((o) => !o)}
        className={`flex h-11 w-11 items-center justify-center rounded-full shadow-lg shadow-black/40 ${
          open ? "bg-highlight text-background" : "bg-surface text-foreground hover:bg-raised"
        }`}
      >
        <Icon name="layers" size={20} />
      </button>
      {open && (
        <div
          id={panelId}
          role="group"
          aria-label="Legend and layers"
          className="absolute top-13 right-0 z-30 w-72 rounded-2xl bg-surface p-4 shadow-xl shadow-black/50"
        >
          <h2 className="text-sm font-extrabold">On our map</h2>
          <ul className="mt-3 flex flex-col gap-1">
            {MARKER_PRECEDENCE.map((kind) => (
              <li key={kind}>
                <label className="flex cursor-pointer items-center gap-3 rounded-xl px-1 py-1.5 hover:bg-raised">
                  <span className="flex h-9 w-9 shrink-0 items-center justify-center">
                    {/* Decorative: the text next to it names the marker. */}
                    {/* eslint-disable-next-line @next/next/no-img-element */}
                    <img src={markerArtUrl(kind)} alt="" className={kind === "plain" ? "h-6 w-6" : "h-9 w-auto"} />
                  </span>
                  <span className="min-w-0 flex-1">
                    <span className="block text-sm font-bold">{MARKER_LABELS[kind].label}</span>
                    <span className="block text-xs text-muted">{MARKER_LABELS[kind].who}</span>
                  </span>
                  <input
                    type="checkbox"
                    checked={visible.has(kind)}
                    onChange={(e) => onToggle(kind, e.target.checked)}
                    aria-label={`Show ${MARKER_LABELS[kind].label.toLowerCase()}`}
                    className="h-5 w-5 shrink-0 accent-[var(--highlight)]"
                  />
                </label>
              </li>
            ))}
          </ul>
          {partnerInitials && (
            <div className="mt-3 flex flex-col gap-2 border-t border-raised pt-3 text-xs text-muted">
              <p className="flex items-center gap-2">
                <Badge url={badgeArtUrl("partner")} text={partnerInitials} dark={false} />
                Set by your partner
              </p>
              <p className="flex items-center gap-2">
                <Badge url={badgeArtUrl("both")} text={partnerInitials} dark />
                Set by both of us
              </p>
            </div>
          )}
          <p className="mt-3 text-xs text-muted">
            When several apply, a place shows the first one in this list.
          </p>
        </div>
      )}
    </div>
  );
}

function Badge({ url, text, dark }: { url: string; text: string; dark: boolean }) {
  return (
    <span
      aria-hidden="true"
      style={{ backgroundImage: `url("${url}")` }}
      className={`inline-flex h-5 w-5 shrink-0 items-center justify-center bg-contain text-[8px] font-extrabold ${
        dark ? "text-background" : "text-foreground"
      }`}
    >
      {text}
    </span>
  );
}
