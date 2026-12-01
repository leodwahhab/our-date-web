"use client";

import { useId, useState } from "react";
import { ApiError } from "@/lib/api/errors";
import { LOGIN_PATH } from "@/lib/auth/paths";
import { useDeleteAccount } from "@/lib/me";
import { Button } from "@/components/ui/button";
import { Card, CardTitle } from "@/components/ui/card";
import { Input, Label } from "@/components/ui/input";

export const CONFIRM_WORD = "DELETE";

export function DeleteAccount() {
  const [open, setOpen] = useState(false);
  const [typed, setTyped] = useState("");
  const deletion = useDeleteAccount();
  const inputId = useId();
  const confirmed = typed.trim() === CONFIRM_WORD;

  function onConfirm() {
    deletion.mutate(undefined, {
      // Full navigation on purpose: drops every bit of in-memory state from the deleted account,
      // and wins over AuthGate's own redirect on sign-out.
      // eslint-disable-next-line @next/next/no-location-assign-relative-destination
      onSuccess: () => window.location.assign(`${LOGIN_PATH}?deleted=1`),
    });
  }

  function onCancel() {
    setOpen(false);
    setTyped("");
    deletion.reset();
  }

  return (
    <Card aria-labelledby="delete-heading">
      <CardTitle id="delete-heading">Delete my account and data</CardTitle>

      {!open ? (
        <>
          <p className="mt-2 text-sm text-muted">
            Permanently removes your OurDate account. You&apos;ll be asked to confirm.
          </p>
          <Button variant="destructive-outline" className="mt-4" onClick={() => setOpen(true)}>
            Delete my account and data
          </Button>
        </>
      ) : (
        <div className="mt-3 flex flex-col gap-3 text-sm">
          <p>This is what happens, and it can&apos;t be undone:</p>
          <ul className="list-disc space-y-1 pl-5 text-muted">
            <li>If you&apos;re in a couple, you leave it first. Your partner keeps their own data and stops seeing yours.</li>
            <li>Your profile, places, favorites, want-to-go list, visits, notes and dates are erased.</li>
            <li>Your sign-in account (email and Google link) is deleted.</li>
          </ul>
          <Label htmlFor={inputId}>Type {CONFIRM_WORD} to confirm</Label>
          <Input
            id={inputId}
            value={typed}
            autoComplete="off"
            onChange={(event) => setTyped(event.target.value)}
            spellCheck={false}
            autoCapitalize="characters"
          />
          {deletion.isError && (
            <p role="alert" className="text-danger-text">
              {deletion.error instanceof ApiError && deletion.error.status === 502
                ? "Your data was deleted, but your sign-in account couldn't be removed. Please try again."
                : "Couldn't delete your account. Nothing was removed. Please try again."}
            </p>
          )}
          <div className="flex flex-wrap gap-3">
            <Button variant="destructive" onClick={onConfirm} disabled={!confirmed || deletion.isPending}>
              {deletion.isPending ? "Deleting…" : "Permanently delete everything"}
            </Button>
            <Button variant="ghost" onClick={onCancel} disabled={deletion.isPending}>
              Cancel
            </Button>
          </div>
        </div>
      )}
    </Card>
  );
}
