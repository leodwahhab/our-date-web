"use client";

import Link from "next/link";
import { Avatar } from "@/components/avatar";
import { useMe } from "@/lib/me";

/** The signed-in user's avatar and name, linking to the Me page. */
export function UserBadge() {
  const { data: me, isPending } = useMe();

  if (isPending) {
    return (
      <span
        aria-label="Loading your profile"
        className="h-9 w-9 animate-pulse rounded-full bg-raised"
      />
    );
  }

  return (
    <Link
      href="/me"
      className="flex items-center gap-2 rounded-full py-1 pr-1 pl-3 font-semibold hover:bg-surface"
    >
      <span className="max-w-[10rem] truncate">{me?.displayName ?? "Me"}</span>
      {me && <Avatar name={me.displayName} avatarUrl={me.avatarUrl} size={36} />}
    </Link>
  );
}
