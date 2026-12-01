"use client";

import { useState } from "react";
import { DownloadMyData } from "@/components/download-my-data";
import { coupleErrorMessage, useLeaveCouple } from "@/lib/couple";

type LeaveCoupleProps = {
  /** The partner's name, or undefined when nobody has joined yet. */
  partnerName?: string;
  onLeft?: () => void;
};

/** Leave flow (plan-ux §6.8): what each person keeps, an export offer, then confirmation. */
export function LeaveCouple({ partnerName, onLeft }: LeaveCoupleProps) {
  const [open, setOpen] = useState(false);
  const leave = useLeaveCouple({ onLeft });

  function onCancel() {
    setOpen(false);
    leave.reset();
  }

  return (
    <section aria-labelledby="leave-heading" className="rounded-2xl bg-surface p-6">
      <h2 id="leave-heading" className="text-lg font-bold">
        Leave our couple
      </h2>

      {!open ? (
        <>
          <p className="mt-2 text-sm text-muted">
            You&apos;ll see exactly what happens to whose data before anything changes.
          </p>
          <button
            type="button"
            onClick={() => setOpen(true)}
            className="mt-4 h-11 rounded-full border border-danger px-5 font-bold text-danger-text"
          >
            Leave our couple
          </button>
        </>
      ) : (
        <div className="mt-3 flex flex-col gap-3 text-sm">
          {partnerName ? (
            <>
              <p>Here&apos;s exactly what happens if you leave:</p>
              <ul className="list-disc space-y-1 pl-5 text-muted">
                <li>
                  Our couple ends for both of us. {partnerName} goes back to exploring solo too.
                </li>
                <li>
                  You keep your own favorites, want-to-go places, visits, ratings and notes, plus a
                  personal copy of our dates.
                </li>
                <li>
                  {partnerName} keeps theirs. You stop seeing each other&apos;s places and solo visits,
                  and each person&apos;s notes are removed from the other&apos;s copies.
                </li>
                <li>
                  Nothing carries over to a future couple. To be a couple again, one of you sends a
                  new invite.
                </li>
              </ul>
            </>
          ) : (
            <p className="text-muted">
              Nobody has joined yet. Leaving deletes this couple and its invite code, so the code
              stops working. Your own places stay yours.
            </p>
          )}

          <div className="rounded-2xl bg-raised p-4">
            <p className="font-semibold">Want a copy first?</p>
            <p className="mt-1 text-muted">Download everything that&apos;s yours as a JSON file.</p>
            <DownloadMyData className="mt-3" />
          </div>

          {leave.isError && (
            <p role="alert" className="text-danger-text">
              {coupleErrorMessage(leave.error)} Nothing was changed.
            </p>
          )}
          <div className="flex flex-wrap gap-3">
            <button
              type="button"
              onClick={() => leave.mutate()}
              disabled={leave.isPending}
              className="h-11 rounded-full bg-danger px-5 font-bold text-danger-foreground disabled:opacity-50"
            >
              {leave.isPending ? "Leaving…" : "Yes, leave our couple"}
            </button>
            <button
              type="button"
              onClick={onCancel}
              disabled={leave.isPending}
              className="h-11 rounded-full px-5 font-bold hover:bg-raised"
            >
              Cancel
            </button>
          </div>
        </div>
      )}
    </section>
  );
}
