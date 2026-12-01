import type { Metadata } from "next";
import { DatesView } from "./dates-view";

export const metadata: Metadata = { title: "Our dates · OurDate" };

export default function DatesPage() {
  return (
    <main className="mx-auto flex w-full max-w-md flex-col gap-6 px-4 py-6">
      <DatesView />
    </main>
  );
}
