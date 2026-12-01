import type { Metadata } from "next";
import { Suspense } from "react";
import { DateScreen } from "../date-screen";

export const metadata: Metadata = { title: "Our date · OurDate" };

export default function DatePage({ params }: PageProps<"/dates/[id]">) {
  return (
    <Suspense fallback={<div className="flex-1 animate-pulse bg-surface" aria-hidden="true" />}>
      {params.then(({ id }) => (
        <DateScreen dateId={id} />
      ))}
    </Suspense>
  );
}
