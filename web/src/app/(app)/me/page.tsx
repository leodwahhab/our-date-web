import type { Metadata } from "next";
import { Profile } from "./profile";

export const metadata: Metadata = { title: "Me · OurDate" };

export default function MePage() {
  return (
    <main className="mx-auto flex w-full max-w-md flex-col gap-6 px-4 py-6">
      <h1 className="text-2xl font-extrabold">Me</h1>
      <Profile />
    </main>
  );
}
