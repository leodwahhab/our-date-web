"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useLocalFlag } from "@/lib/browser";
import { coupleErrorMessage, useCreateCouple, useMyCouple } from "@/lib/couple";
import { useMe } from "@/lib/me";

export const WELCOME_DISMISSED_KEY = "ourdate:welcome-dismissed";

/**
 * First-run choice for people without a couple: create one, join with a code, or explore solo.
 * Hidden once they are in a couple or chose "Skip" (remembered in this browser).
 */
export function Welcome() {
  const router = useRouter();
  const { data: couple, isPending } = useMyCouple();
  const { data: me } = useMe();
  const [dismissed, setDismissed] = useLocalFlag(WELCOME_DISMISSED_KEY);
  const create = useCreateCouple();

  if (isPending || couple !== null || dismissed) return null;

  return (
    <section
      aria-labelledby="welcome-heading"
      className="w-full max-w-md rounded-2xl bg-surface p-6 text-left"
    >
      <h2 id="welcome-heading" className="text-xl font-extrabold">
        {me ? `Welcome, ${me.displayName}!` : "Welcome!"}
      </h2>
      <p className="mt-2 text-sm text-muted">
        OurDate is a map for two. Start our couple and invite your partner, or join theirs.
      </p>
      <div className="mt-4 flex flex-col gap-3">
        <button
          type="button"
          disabled={create.isPending}
          onClick={() => create.mutate(undefined, { onSuccess: () => router.push("/us") })}
          className="h-11 rounded-full bg-brand px-5 font-extrabold text-brand-foreground disabled:opacity-50"
        >
          {create.isPending ? "Creating…" : "Create our couple"}
        </button>
        <Link href="/join" className="h-11 content-center rounded-full bg-raised px-5 text-center font-bold">
          I have an invite code
        </Link>
        <button
          type="button"
          onClick={() => setDismissed(true)}
          className="h-11 rounded-full px-5 font-bold text-muted hover:bg-raised"
        >
          Skip, explore solo
        </button>
      </div>
      {create.isError && (
        <p role="alert" className="mt-3 text-sm text-danger-text">
          {coupleErrorMessage(create.error)}
        </p>
      )}
    </section>
  );
}
