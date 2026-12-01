import type { Metadata } from "next";
import { OurPlaces } from "./our-places";
import { UsView } from "./us-view";

export const metadata: Metadata = { title: "Us · OurDate" };

export default function UsPage() {
  return (
    <main className="mx-auto flex w-full max-w-md flex-col gap-6 px-4 py-6">
      <h1 className="text-2xl font-extrabold">Us</h1>
      <UsView places={<OurPlaces />} />
    </main>
  );
}
