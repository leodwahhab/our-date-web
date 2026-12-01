"use client";

import { useState } from "react";
import { useCanShare, useOrigin } from "@/lib/browser";
import {
  coupleErrorMessage,
  formatInviteCode,
  inviteLink,
  useRegenerateInvite,
  type Invite,
} from "@/lib/couple";

const dateFormat = new Intl.DateTimeFormat(undefined, { dateStyle: "medium" });

/** The invite code and link: copy, share, regenerate. */
export function InviteCard({ invite }: { invite: Invite }) {
  const origin = useOrigin();
  const canShare = useCanShare();
  const regenerate = useRegenerateInvite();
  const [status, setStatus] = useState("");
  const link = inviteLink(origin, invite.code);
  const code = formatInviteCode(invite.code);

  async function copy(text: string, what: string) {
    try {
      await navigator.clipboard.writeText(text);
      setStatus(`${what} copied.`);
    } catch {
      setStatus(`Couldn't copy. Select the ${what.toLowerCase()} and copy it by hand.`);
    }
  }

  async function share() {
    try {
      await navigator.share({
        title: "Join me on OurDate",
        text: `Let's plan our dates together on OurDate. My invite code is ${code}.`,
        url: link,
      });
    } catch {
      // Closing the share sheet rejects too; nothing to report.
    }
  }

  function onRegenerate() {
    setStatus("");
    regenerate.mutate(undefined, {
      onSuccess: () => setStatus("New code ready. The old one no longer works."),
    });
  }

  return (
    <section aria-labelledby="invite-heading" className="rounded-2xl bg-surface p-6">
      <h2 id="invite-heading" className="text-lg font-bold">
        Invite your partner
      </h2>

      {invite.expired ? (
        <p className="mt-2 text-sm text-danger-text">
          This invite expired on {dateFormat.format(new Date(invite.expiresAt))}. Make a new code to
          share.
        </p>
      ) : (
        <>
          <p className="mt-2 text-sm text-muted">
            Send this link or code. When your partner opens it while signed in, they join right
            away. It works once and expires on {dateFormat.format(new Date(invite.expiresAt))}.
          </p>
          <p
            aria-label="Invite code"
            className="mt-4 rounded-2xl bg-raised py-3 text-center font-mono text-3xl font-extrabold tracking-widest text-highlight"
          >
            {code}
          </p>
          <p className="mt-2 text-center text-sm break-all text-muted">{link}</p>
          <div className="mt-4 flex flex-wrap gap-3">
            {canShare && (
              <button
                type="button"
                onClick={share}
                className="h-11 rounded-full bg-brand px-5 font-extrabold text-brand-foreground"
              >
                Share invite
              </button>
            )}
            <button
              type="button"
              onClick={() => copy(link, "Link")}
              className={
                canShare
                  ? "h-11 rounded-full bg-raised px-5 font-bold"
                  : "h-11 rounded-full bg-brand px-5 font-extrabold text-brand-foreground"
              }
            >
              Copy link
            </button>
            <button
              type="button"
              onClick={() => copy(invite.code, "Code")}
              className="h-11 rounded-full bg-raised px-5 font-bold"
            >
              Copy code
            </button>
          </div>
        </>
      )}

      <div className="mt-4">
        <button
          type="button"
          onClick={onRegenerate}
          disabled={regenerate.isPending}
          className="text-sm font-semibold text-highlight underline-offset-4 hover:underline disabled:opacity-50"
        >
          {regenerate.isPending ? "Making a new code…" : "Make a new code"}
        </button>
        {!invite.expired && (
          <span className="ml-2 text-sm text-muted">(the current one stops working)</span>
        )}
      </div>

      <p aria-live="polite" className="mt-2 min-h-5 text-sm">
        {regenerate.isError ? (
          <span role="alert" className="text-danger-text">
            {coupleErrorMessage(regenerate.error)}
          </span>
        ) : (
          status
        )}
      </p>
    </section>
  );
}
