import type { Metadata } from "next";
import { Suspense } from "react";
import { LoadingState } from "@/components/ui/states";
import { JoinInvite } from "./join-invite";

export const metadata: Metadata = { title: "Join your partner · OurDate" };

/**
 * Invite link landing (`/join/K7M2QX9P`). Signed-out visitors are sent to /login and come back
 * here afterwards (src/proxy.ts keeps the path in `next`).
 */
export default function JoinWithCodePage({ params }: PageProps<"/join/[code]">) {
  return (
    <main className="mx-auto flex w-full max-w-md flex-col gap-6 px-4 py-6">
      <h1 className="text-2xl font-extrabold">Join your partner</h1>
      <Suspense fallback={<JoinSkeleton />}>
        {params.then(({ code }) => (
          <JoinInvite code={code} />
        ))}
      </Suspense>
    </main>
  );
}

function JoinSkeleton() {
  return <LoadingState label="Checking the invite" height="h-64" />;
}
