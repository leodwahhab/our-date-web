"use client";

import Link from "next/link";
import { Avatar } from "@/components/avatar";
import { Logo } from "@/components/logo";
import { Button, buttonVariants } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { LoadingState } from "@/components/ui/states";
import { problemCode } from "@/lib/api/errors";
import {
  COUPLE_ERRORS,
  coupleErrorMessage,
  useInvitePreview,
  useJoinCouple,
} from "@/lib/couple";

const linkButton = buttonVariants({ variant: "secondary" });
const primaryButton = buttonVariants();

/** Shows who invited the caller and lets them join, or explains why they can't. */
export function JoinInvite({ code }: { code: string }) {
  const preview = useInvitePreview(code);
  const join = useJoinCouple();

  if (join.isSuccess) {
    const partner = join.data.partner;
    return (
      <Card role="status" className="flex flex-col items-center gap-4 text-center">
        {partner ? (
          <Avatar name={partner.displayName} avatarUrl={partner.avatarUrl} size={72} />
        ) : (
          <Logo variant="mark" height={56} alt="" />
        )}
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
      </Card>
    );
  }

  if (preview.isPending) {
    return <LoadingState label="Checking the invite" height="h-64" />;
  }

  if (preview.isError) {
    return <JoinProblem error={preview.error} />;
  }

  const inviter = preview.data.inviter;
  return (
    <Card className="flex flex-col items-center gap-4 text-center">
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
        <Button onClick={() => join.mutate(code)} disabled={join.isPending}>
          {join.isPending ? "Joining…" : `Join ${inviter.displayName}`}
        </Button>
        <Link href="/" className={buttonVariants({ variant: "ghost" })}>
          Not now
        </Link>
      </div>
    </Card>
  );
}

function JoinProblem({ error }: { error: unknown }) {
  const code = problemCode(error);

  if (code === COUPLE_ERRORS.alreadyInCouple) {
    return (
      <Card role="alert">
        <h2 className="text-lg font-extrabold">Leave your current couple first</h2>
        <p className="mt-2 text-sm text-muted">
          You can be in one couple at a time. To accept this invite, leave your current couple on the
          Us page, then open this link again.
        </p>
        <Link href="/us" className={`mt-4 ${linkButton}`}>
          Go to Us
        </Link>
      </Card>
    );
  }

  return (
    <Card role="alert">
      <h2 className="text-lg font-extrabold">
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
    </Card>
  );
}
