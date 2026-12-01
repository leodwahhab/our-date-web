"use client";

import Link from "next/link";
import { Avatar } from "@/components/avatar";
import { problemCode } from "@/lib/api/errors";
import {
  COUPLE_ERRORS,
  coupleErrorMessage,
  useInvitePreview,
  useJoinCouple,
} from "@/lib/couple";

const linkButton = "h-11 content-center rounded-full bg-raised px-5 font-bold";
const primaryButton =
  "h-11 content-center rounded-full bg-brand px-5 font-extrabold text-brand-foreground disabled:opacity-50";

/** Shows who invited the caller and lets them join, or explains why they can't. */
export function JoinInvite({ code }: { code: string }) {
  const preview = useInvitePreview(code);
  const join = useJoinCouple();

  if (join.isSuccess) {
    const partner = join.data.partner;
    return (
      <section role="status" className="flex flex-col items-center gap-4 rounded-2xl bg-surface p-6 text-center">
        {partner && <Avatar name={partner.displayName} avatarUrl={partner.avatarUrl} size={72} />}
        <h2 className="text-xl font-extrabold">
          {partner ? `You and ${partner.displayName} are a couple now` : "You're in!"}
        </h2>
        <p className="text-sm text-muted">
          Your favorites and want-to-go places now show up for each other. Let&apos;s plan something
          for us.
        </p>
        <div className="flex flex-wrap justify-center gap-3">
          <Link href="/" className={primaryButton}>
            Go to our map
          </Link>
          <Link href="/us" className={linkButton}>
            See us
          </Link>
        </div>
      </section>
    );
  }

  if (preview.isPending) {
    return <div aria-label="Checking the invite" className="h-48 animate-pulse rounded-2xl bg-surface" />;
  }

  if (preview.isError) {
    return <JoinProblem error={preview.error} />;
  }

  const inviter = preview.data.inviter;
  return (
    <section className="flex flex-col items-center gap-4 rounded-2xl bg-surface p-6 text-center">
      <Avatar name={inviter.displayName} avatarUrl={inviter.avatarUrl} size={72} />
      <h2 className="text-xl font-extrabold">{inviter.displayName} invited you to be a couple</h2>
      <ul className="space-y-1 text-left text-sm text-muted">
        <li>You&apos;ll see each other&apos;s favorites and want-to-go places, including ones you saved before.</li>
        <li>You&apos;ll plan dates together and share the visits you make together.</li>
        <li>Your solo visits stay private.</li>
      </ul>
      {join.isError && (
        <p role="alert" className="text-sm text-danger-text">
          {coupleErrorMessage(join.error)}
        </p>
      )}
      <div className="flex flex-wrap justify-center gap-3">
        <button
          type="button"
          onClick={() => join.mutate(code)}
          disabled={join.isPending}
          className={primaryButton}
        >
          {join.isPending ? "Joining…" : `Join ${inviter.displayName}`}
        </button>
        <Link href="/" className={linkButton}>
          Not now
        </Link>
      </div>
    </section>
  );
}

function JoinProblem({ error }: { error: unknown }) {
  const code = problemCode(error);

  if (code === COUPLE_ERRORS.alreadyInCouple) {
    return (
      <section role="alert" className="rounded-2xl bg-surface p-6">
        <h2 className="text-lg font-bold">Leave your current couple first</h2>
        <p className="mt-2 text-sm text-muted">
          You can be in one couple at a time. To accept this invite, leave your current couple on the
          Us page, then open this link again.
        </p>
        <Link href="/us" className={`mt-4 inline-block ${linkButton}`}>
          Go to Us
        </Link>
      </section>
    );
  }

  return (
    <section role="alert" className="rounded-2xl bg-surface p-6">
      <h2 className="text-lg font-bold">
        {code === COUPLE_ERRORS.alreadyInThisCouple ? "This is our invite" : "This invite doesn't work"}
      </h2>
      <p className="mt-2 text-sm text-muted">{coupleErrorMessage(error)}</p>
      <div className="mt-4 flex flex-wrap gap-3">
        {code === COUPLE_ERRORS.alreadyInThisCouple ? (
          <Link href="/us" className={linkButton}>
            Go to Us
          </Link>
        ) : (
          <Link href="/join" className={linkButton}>
            Enter a different code
          </Link>
        )}
        <Link href="/" className={linkButton}>
          Go to our map
        </Link>
      </div>
    </section>
  );
}
