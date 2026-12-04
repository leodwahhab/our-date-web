import type { Metadata } from "next";
import { Suspense } from "react";
import { LoadingState } from "@/components/ui/states";
import { JoinScreen } from "./join-screen";

export const metadata: Metadata = { title: "Join your partner · OurDate" };

/**
 * `/join`: type an invite code. `/join?code=K7M2QX9P` (the invite link): who invited you, and a
 * button to join. Signed-out visitors are sent to /login and come back here afterwards.
 */
export default function JoinPage() {
  return (
    <main className="mx-auto flex w-full max-w-md flex-col gap-6 px-4 py-6">
      <Suspense fallback={<LoadingState label="Checking the invite" height="h-64" />}>
        <JoinScreen />
      </Suspense>
    </main>
  );
}
