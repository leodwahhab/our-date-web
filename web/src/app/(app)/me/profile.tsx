"use client";

import { useRouter } from "next/navigation";
import { useState, type FormEvent } from "react";
import { Avatar } from "@/components/avatar";
import { signOut } from "@/lib/auth/actions";
import { LOGIN_PATH } from "@/lib/auth/paths";
import { useMe, useUpdateDisplayName, type Me } from "@/lib/me";

export function Profile() {
  const { data: me, isPending, isError, refetch } = useMe();

  if (isPending) {
    return <div aria-label="Loading your profile" className="h-40 animate-pulse rounded-2xl bg-surface" />;
  }
  if (isError) {
    return (
      <div role="alert" className="rounded-2xl bg-surface p-6">
        <p>We couldn&apos;t load your profile.</p>
        <button
          type="button"
          onClick={() => refetch()}
          className="mt-3 font-semibold text-highlight underline-offset-4 hover:underline"
        >
          Try again
        </button>
      </div>
    );
  }

  return (
    <>
      <section className="flex flex-col items-center gap-4 rounded-2xl bg-surface p-6">
        <Avatar name={me.displayName} avatarUrl={me.avatarUrl} size={88} />
        {me.email && <p className="text-sm text-muted">{me.email}</p>}
        <DisplayNameForm me={me} />
      </section>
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
      <label htmlFor="displayName" className="text-sm font-semibold">
        Display name
      </label>
      <div className="flex gap-2">
        <input
          id="displayName"
          value={name}
          maxLength={80}
          required
          onChange={(event) => setName(event.target.value)}
          className="h-11 min-w-0 flex-1 rounded-2xl bg-raised px-4"
        />
        <button
          type="submit"
          disabled={!trimmed || unchanged || update.isPending}
          className="h-11 rounded-full bg-brand px-5 font-extrabold text-brand-foreground disabled:opacity-50"
        >
          Save
        </button>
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
    <button
      type="button"
      onClick={onClick}
      disabled={busy}
      className="h-11 rounded-full bg-surface font-bold hover:bg-raised disabled:opacity-60"
    >
      Sign out
    </button>
  );
}
