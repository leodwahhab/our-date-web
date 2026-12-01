"use client";

import { useState } from "react";
import { Button } from "@/components/ui/button";
import { Card, CardTitle } from "@/components/ui/card";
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
    <Card aria-labelledby="invite-heading">
      <CardTitle id="invite-heading">Invite your partner</CardTitle>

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
            className="mt-4 rounded-card bg-raised py-3 text-center font-mono text-3xl font-extrabold tracking-widest text-highlight"
          >
            {code}
          </p>
          <p className="mt-2 text-center text-sm break-all text-muted">{link}</p>
          <div className="mt-4 flex flex-wrap gap-3">
            {canShare && <Button onClick={share}>Share invite</Button>}
            <Button variant={canShare ? "secondary" : "primary"} onClick={() => copy(link, "Link")}>
              Copy link
            </Button>
            <Button variant="secondary" onClick={() => copy(invite.code, "Code")}>
              Copy code
            </Button>
          </div>
        </>
      )}

      <div className="mt-4">
        <Button variant="link" onClick={onRegenerate} disabled={regenerate.isPending}>
          {regenerate.isPending ? "Making a new code…" : "Make a new code"}
        </Button>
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
    </Card>
  );
}
