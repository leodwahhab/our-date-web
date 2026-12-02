import type { Metadata } from "next";
import { Suspense } from "react";
import { SavedDateScreen } from "./saved-date-screen";

export const metadata: Metadata = { title: "Our date · OurDate" };

/** A saved date: `/dates/view?id=…` (see datePath in src/lib/routes.ts). */
export default function DatePage() {
  return (
    <Suspense fallback={<div className="flex-1 animate-pulse bg-surface" aria-hidden="true" />}>
      <SavedDateScreen />
    </Suspense>
  );
}
