"use client";

import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { DateScreen } from "../date-screen";

/** Reads the date id from the query string (a static export can't render one page per id). */
export function SavedDateScreen() {
  const id = useSearchParams().get("id");
  if (!id) {
    return (
      <main className="mx-auto flex w-full max-w-md flex-col gap-4 px-4 py-6">
        <h1 className="text-2xl font-extrabold">Our date</h1>
        <p role="alert" className="text-danger-text">
          This link doesn&apos;t point to a date.
        </p>
        <Link href="/dates" className="self-start rounded-full bg-raised px-4 py-2 font-bold">
          Back to our dates
        </Link>
      </main>
    );
  }
  return <DateScreen key={id} dateId={id} />;
}
