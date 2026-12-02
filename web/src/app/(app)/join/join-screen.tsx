"use client";

import { useSearchParams } from "next/navigation";
import { EnterCode } from "./enter-code";
import { JoinInvite } from "./join-invite";

export function JoinScreen() {
  const code = useSearchParams().get("code");
  if (code) {
    return (
      <>
        <h1 className="text-2xl font-extrabold">Join your partner</h1>
        <JoinInvite key={code} code={code} />
      </>
    );
  }
  return (
    <>
      <header>
        <h1 className="text-2xl font-extrabold">Join your partner</h1>
        <p className="mt-2 text-muted">
          Enter the code your partner sent you, or just open their invite link.
        </p>
      </header>
      <EnterCode />
    </>
  );
}
