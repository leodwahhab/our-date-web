"use client";

import { useRouter } from "next/navigation";
import { useState, type FormEvent } from "react";
import { Avatar } from "@/components/avatar";
import { signOut } from "@/lib/auth/actions";
import { LOGIN_PATH } from "@/lib/auth/paths";
import { useMe, useUpdateDisplayName, type Me } from "@/lib/me";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Input, Label } from "@/components/ui/input";
import { ErrorState, LoadingState } from "@/components/ui/states";

export function Profile() {
  const { data: me, isPending, isError, refetch } = useMe();

  if (isPending) {
    return <LoadingState label="Loading your profile" height="h-56" />;
  }
  if (isError) {
    return (
      <ErrorState
        title="We couldn't load your profile."
        description="Check your connection, then try again."
        onRetry={() => refetch()}
      />
    );
  }

  return (
    <>
      <Card aria-label="Profile" className="flex flex-col items-center gap-4">
        <Avatar name={me.displayName} avatarUrl={me.avatarUrl} size={88} />
        <div className="text-center">
          <p className="text-xl font-extrabold">{me.displayName}</p>
          {me.email && <p className="text-sm text-muted">{me.email}</p>}
        </div>
        <DisplayNameForm me={me} />
      </Card>
      <SignOutButton />
    </>
  );
}

export function DisplayNameForm({ me }: { me: Me }) {
  const [name, setName] = useState(me.displayName);
  const update = useUpdateDisplayName();
  const trimmed = name.trim();
  const unchanged = trimmed === me.displayName;

  function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (trimmed && !unchanged) update.mutate(trimmed);
  }

  return (
    <form onSubmit={onSubmit} className="flex w-full flex-col gap-2">
      <Label htmlFor="displayName">Display name</Label>
      <div className="flex gap-2">
        <Input
          id="displayName"
          value={name}
          maxLength={80}
          required
          onChange={(event) => setName(event.target.value)}
          className="min-w-0 flex-1"
        />
        <Button type="submit" disabled={!trimmed || unchanged || update.isPending}>
          Save
        </Button>
      </div>
      <p aria-live="polite" className="min-h-5 text-sm">
        {update.isError && <span className="text-danger-text">Couldn&apos;t save. Try again.</span>}
        {update.isSuccess && unchanged && <span className="text-muted">Saved.</span>}
      </p>
    </form>
  );
}

function SignOutButton() {
  const router = useRouter();
  const [busy, setBusy] = useState(false);

  async function onClick() {
    setBusy(true);
    await signOut();
    router.replace(LOGIN_PATH);
  }

  return (
    <Button variant="secondary" onClick={onClick} disabled={busy} className="bg-surface shadow-soft hover:bg-raised">
      {busy ? "Signing out…" : "Sign out"}
    </Button>
  );
}
