"use client";

import { useState } from "react";
import { Avatar } from "@/components/avatar";
import { Icon } from "@/components/map/icons";
import { formatVisitedOn, type Visit } from "@/lib/visits";
import { RatingStars } from "./rating-input";

type VisitHistoryProps = {
  visits: Visit[];
  /** Ids of visits being deleted (their buttons are disabled). */
  deleting?: ReadonlySet<string>;
  onEdit: (visit: Visit) => void;
  onDelete: (visit: Visit) => void;
};

function whenLabel(visit: Visit) {
  return formatVisitedOn(visit.visitedOn) ?? "Some time ago";
}

/**
 * Our visits to one place: mine (with edit and delete) and my partner's visits together (read
 * only). Solo visits only ever come back for their owner, so everything here is ours to see.
 */
export function VisitHistory({ visits, deleting, onEdit, onDelete }: VisitHistoryProps) {
  const [confirming, setConfirming] = useState<string | null>(null);
  if (visits.length === 0) return null;

  return (
    <ul className="flex flex-col gap-2" aria-label="Our visits here">
      {visits.map((v) => {
        const when = whenLabel(v);
        const who = v.mine ? "You" : v.owner.displayName;
        const busy = deleting?.has(v.id) ?? false;
        return (
          <li key={v.id} className="flex flex-col gap-2 rounded-2xl bg-raised p-3">
            <div className="flex items-center gap-2">
              <Avatar name={v.owner.displayName} avatarUrl={v.owner.avatarUrl} size={24} />
              <p className="min-w-0 flex-1 text-sm">
                <span className="font-bold">{who}</span>
                <span className="text-muted"> · {when}</span>
              </p>
              {v.joint ? (
                <span className="inline-flex items-center gap-1 rounded-full bg-brand px-2 py-0.5 text-xs font-extrabold text-brand-foreground">
                  <Icon name="heart" size={12} filled />
                  Together
                </span>
              ) : (
                <span className="inline-flex items-center gap-1 rounded-full border border-dashed border-muted px-2 py-0.5 text-xs font-bold text-muted">
                  Just me
                </span>
              )}
            </div>
            {v.rating !== undefined && v.rating !== null && <RatingStars rating={v.rating} />}
            {v.note && <p className="text-sm whitespace-pre-line">{v.note}</p>}
            {v.mine &&
              (confirming === v.id ? (
                <div role="group" aria-label="Delete this visit?" className="flex items-center gap-2 text-sm">
                  <span className="flex-1 font-semibold">Delete this visit?</span>
                  <button
                    type="button"
                    disabled={busy}
                    onClick={() => {
                      setConfirming(null);
                      onDelete(v);
                    }}
                    className="h-9 rounded-full bg-danger px-4 font-bold text-danger-foreground disabled:opacity-50"
                  >
                    Delete
                  </button>
                  <button
                    type="button"
                    onClick={() => setConfirming(null)}
                    className="h-9 rounded-full bg-surface px-4 font-bold"
                  >
                    Keep it
                  </button>
                </div>
              ) : (
                <div className="flex justify-end gap-1">
                  <button
                    type="button"
                    aria-label={`Edit visit from ${when}`}
                    disabled={busy}
                    onClick={() => onEdit(v)}
                    className="flex h-9 w-9 items-center justify-center rounded-full text-muted hover:bg-surface hover:text-foreground disabled:opacity-50"
                  >
                    <Icon name="pencil" size={18} />
                  </button>
                  <button
                    type="button"
                    aria-label={`Delete visit from ${when}`}
                    disabled={busy}
                    onClick={() => setConfirming(v.id)}
                    className="flex h-9 w-9 items-center justify-center rounded-full text-muted hover:bg-surface hover:text-danger-text disabled:opacity-50"
                  >
                    <Icon name="trash" size={18} />
                  </button>
                </div>
              ))}
          </li>
        );
      })}
    </ul>
  );
}
