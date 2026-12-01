import type { Metadata } from "next";
import Link from "next/link";
import { DownloadMyData } from "@/components/download-my-data";
import { Card, CardTitle } from "@/components/ui/card";
import { DeleteAccount } from "./delete-account";
import { Profile } from "./profile";

export const metadata: Metadata = { title: "Me · OurDate" };

export default function MePage() {
  return (
    <main className="mx-auto flex w-full max-w-md flex-col gap-6 px-4 py-6">
      <h1 className="text-2xl font-extrabold">Me</h1>
      <Profile />

      <Card aria-labelledby="privacy-heading">
        <CardTitle id="privacy-heading">Privacy</CardTitle>
        <ul className="mt-2 list-disc space-y-1 pl-5 text-sm text-muted">
          <li>
            <span className="font-semibold text-foreground">Your partner sees your favorites and want-to-go places</span>{" "}
            while you&apos;re a couple, including ones you saved before.
          </li>
          <li>Your solo visits stay yours. Visits together, with their notes, are shared with your partner.</li>
          <li>Your location is used only while the map is open and is never stored.</li>
        </ul>
        <Link
          href="/privacy"
          className="mt-3 inline-block text-sm font-semibold text-highlight underline-offset-4 hover:underline"
        >
          Read the privacy policy
        </Link>
        <DownloadMyData className="mt-4" />
      </Card>

      <DeleteAccount />
    </main>
  );
}
