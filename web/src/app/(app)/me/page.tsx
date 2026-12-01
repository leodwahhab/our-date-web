import type { Metadata } from "next";
import Link from "next/link";
import { DownloadMyData } from "@/components/download-my-data";
import { DeleteAccount } from "./delete-account";
import { Profile } from "./profile";

export const metadata: Metadata = { title: "Me · OurDate" };

export default function MePage() {
  return (
    <main className="mx-auto flex w-full max-w-md flex-col gap-6 px-4 py-6">
      <h1 className="text-2xl font-extrabold">Me</h1>
      <Profile />

      <section aria-labelledby="privacy-heading" className="rounded-2xl bg-surface p-6">
        <h2 id="privacy-heading" className="text-lg font-bold">
          Privacy
        </h2>
        <p className="mt-2 text-sm text-muted">
          When you&apos;re in a couple, your partner sees your favorites and want-to-go places. Your
          location is used only while the map is open and is never stored.
        </p>
        <Link
          href="/privacy"
          className="mt-3 inline-block text-sm font-semibold text-highlight underline-offset-4 hover:underline"
        >
          Read the privacy policy
        </Link>
        <DownloadMyData className="mt-4" />
      </section>

      <DeleteAccount />
    </main>
  );
}
