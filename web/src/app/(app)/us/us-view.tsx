"use client";

import Link from "next/link";
import { useState, type ReactNode } from "react";
import { Avatar } from "@/components/avatar";
import { Button, buttonVariants } from "@/components/ui/button";
import { Card, CardDescription, CardTitle } from "@/components/ui/card";
import { ErrorState, LoadingState } from "@/components/ui/states";
import {
  coupleErrorMessage,
  useCreateCouple,
  useMyCouple,
  type Couple,
} from "@/lib/couple";
import { InviteCard } from "./invite-card";
import { LeaveCouple } from "./leave-couple";

const dateFormat = new Intl.DateTimeFormat(undefined, { dateStyle: "long" });

type UsViewProps = {
  /** Our shared places list, shown above the leave flow. */
  places?: ReactNode;
};

/** The Us tab: partner, invite, our places and (when solo) how to start a couple. */
export function UsView({ places }: UsViewProps) {
  const { data: couple, isPending, isError, refetch } = useMyCouple();
  const [justLeft, setJustLeft] = useState(false);

  if (isPending) {
    return <LoadingState label="Loading our couple" height="h-48" />;
  }
  if (isError) {
    return (
      <ErrorState
        title="We couldn't load your couple."
        description="Check your connection, then try again."
        onRetry={() => refetch()}
      />
    );
  }
  if (!couple) {
    return (
      <>
        {justLeft && (
          <p role="status" className="rounded-card bg-surface p-4 text-sm shadow-soft">
            You left the couple. Everything that&apos;s yours is still here.
          </p>
        )}
        <Solo />
        {places}
      </>
    );
  }
  return <Together couple={couple} places={places} onLeft={() => setJustLeft(true)} />;
}

function Solo() {
  const create = useCreateCouple();

  return (
    <Card>
      <CardTitle>It&apos;s just you for now</CardTitle>
      <CardDescription>
        Start a couple and invite your partner. You&apos;ll see each other&apos;s favorites and
        want-to-go places and plan dates together. Your solo visits stay yours.
      </CardDescription>
      <div className="mt-4 flex flex-wrap items-center gap-3">
        <Button onClick={() => create.mutate()} disabled={create.isPending}>
          {create.isPending ? "Creating…" : "Create our couple"}
        </Button>
        <Link href="/join" className={buttonVariants({ variant: "secondary" })}>
          I have an invite code
        </Link>
      </div>
      {create.isError && (
        <p role="alert" className="mt-3 text-sm text-danger-text">
          {coupleErrorMessage(create.error)}
        </p>
      )}
    </Card>
  );
}

function Together({ couple, places, onLeft }: { couple: Couple; places?: ReactNode; onLeft: () => void }) {
  const partner = couple.partner;

  return (
    <>
      {partner ? (
        <Card aria-labelledby="partner-heading" className="flex items-center gap-4">
          <Avatar name={partner.displayName} avatarUrl={partner.avatarUrl} size={64} />
          <div className="min-w-0">
            <p className="text-sm text-muted">Your partner</p>
            <h2 id="partner-heading" className="truncate text-xl font-extrabold">
              {partner.displayName}
            </h2>
            <p className="text-sm text-muted">
              Together on OurDate since {dateFormat.format(new Date(partner.joinedAt))}
            </p>
          </div>
        </Card>
      ) : (
        <Card>
          <CardTitle>Waiting for your partner</CardTitle>
          <CardDescription>
            Our couple is ready. Once your partner joins, you&apos;ll see each other here.
          </CardDescription>
        </Card>
      )}
      {couple.invite && <InviteCard invite={couple.invite} />}
      {places}
      <LeaveCouple partnerName={partner?.displayName} onLeft={onLeft} />
    </>
  );
}
