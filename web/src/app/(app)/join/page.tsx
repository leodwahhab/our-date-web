import type { Metadata } from "next";
import { EnterCode } from "./enter-code";

export const metadata: Metadata = { title: "Join your partner · OurDate" };

export default function JoinPage() {
  return (
    <main className="mx-auto flex w-full max-w-md flex-col gap-6 px-4 py-6">
      <header>
        <h1 className="text-2xl font-extrabold">Join your partner</h1>
        <p className="mt-2 text-muted">
          Enter the code your partner sent you, or just open their invite link.
        </p>
      </header>
      <EnterCode />
    </main>
  );
}
