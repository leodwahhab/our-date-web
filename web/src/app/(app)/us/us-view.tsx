"use client";

import Link from "next/link";
import { Avatar } from "@/components/avatar";
import {
  coupleErrorMessage,
  useCreateCouple,
  useMyCouple,
  type Couple,
} from "@/lib/couple";
import { InviteCard } from "./invite-card";

const dateFormat = new Intl.DateTimeFormat(undefined, { dateStyle: "long" });

/** The Us tab: partner, invite, and (when solo) how to start a couple. */
export function UsView() {
  const { data: couple, isPending, isError, refetch } = useMyCouple();

  if (isPending) {
    return <div aria-label="Loading our couple" className="h-48 animate-pulse rounded-2xl bg-surface" />;
  }
  if (isError) {
    return (
      <div role="alert" className="rounded-2xl bg-surface p-6">
        <p>We couldn&apos;t load your couple.</p>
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
  if (!couple) return <Solo />;
  return <Together couple={couple} />;
}

function Solo() {
  const create = useCreateCouple();

  return (
    <section className="rounded-2xl bg-surface p-6">
      <h2 className="text-lg font-bold">It&apos;s just you for now</h2>
      <p className="mt-2 text-sm text-muted">
        Start a couple and invite your partner. You&apos;ll see each other&apos;s favorites and
        want-to-go places and plan dates together. Your solo visits stay yours.
      </p>
      <div className="mt-4 flex flex-wrap items-center gap-3">
        <button
          type="button"
          onClick={() => create.mutate()}
          disabled={create.isPending}
          className="h-11 rounded-full bg-brand px-5 font-extrabold text-background disabled:opacity-50"
        >
          {create.isPending ? "Creating…" : "Create our couple"}
        </button>
        <Link
          href="/join"
          className="h-11 content-center rounded-full bg-raised px-5 font-bold"
        >
          I have an invite code
        </Link>
      </div>
      {create.isError && (
        <p role="alert" className="mt-3 text-sm text-danger-text">
          {coupleErrorMessage(create.error)}
        </p>
      )}
    </section>
  );
}

function Together({ couple }: { couple: Couple }) {
  const partner = couple.partner;

  return (
    <>
      {partner ? (
        <section
          aria-labelledby="partner-heading"
          className="flex items-center gap-4 rounded-2xl bg-surface p-6"
        >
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
        </section>
      ) : (
        <section className="rounded-2xl bg-surface p-6">
          <h2 className="text-lg font-bold">Waiting for your partner</h2>
          <p className="mt-2 text-sm text-muted">
            Our couple is ready. Once your partner joins, you&apos;ll see each other here.
          </p>
        </section>
      )}
      {couple.invite && <InviteCard invite={couple.invite} />}
    </>
  );
}
