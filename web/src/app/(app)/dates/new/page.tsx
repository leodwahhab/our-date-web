import type { Metadata } from "next";
import { Suspense } from "react";
import { DateScreen } from "../date-screen";

export const metadata: Metadata = { title: "Plan a date · OurDate" };

export default function NewDatePage() {
  // The new date's default time is "tomorrow at 7 pm" (the current time): render it in the browser.
  return (
    <Suspense fallback={<div className="flex-1 animate-pulse bg-surface" aria-hidden="true" />}>
      <DateScreen dateId={null} />
    </Suspense>
  );
}
