"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { Logo } from "@/components/logo";
import { Button, buttonVariants } from "@/components/ui/button";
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
      className="w-full max-w-md rounded-sheet bg-surface p-6 text-left shadow-float"
    >
      <Logo variant="mark" height={44} alt="" className="mb-3" />
      <h2 id="welcome-heading" className="text-xl font-extrabold">
        {me ? `Welcome, ${me.displayName}!` : "Welcome!"}
      </h2>
      <p className="mt-2 text-sm text-muted">
        OurDate is a map for two. Start our couple and invite your partner, or join theirs. You can
        always explore on your own first.
      </p>
      <div className="mt-4 flex flex-col gap-3">
        <Button
          disabled={create.isPending}
          onClick={() => create.mutate(undefined, { onSuccess: () => router.push("/us") })}
        >
          {create.isPending ? "Creating…" : "Create our couple"}
        </Button>
        <Link href="/join" className={buttonVariants({ variant: "secondary" })}>
          I have an invite code
        </Link>
        <Button variant="ghost" className="text-muted hover:text-foreground" onClick={() => setDismissed(true)}>
          Skip, explore solo
        </Button>
      </div>
      {create.isError && (
        <p role="alert" className="mt-3 text-sm text-danger-text">
          {coupleErrorMessage(create.error)}
        </p>
      )}
    </section>
  );
}
