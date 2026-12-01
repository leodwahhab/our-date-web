import type { Metadata } from "next";
import Link from "next/link";
import { Logo } from "@/components/logo";

export const metadata: Metadata = {
  title: "Privacy policy · OurDate",
  description: "What OurDate stores, who sees it, and how to delete it.",
};

/** Public: linked from the login page and from Me. Keep it short and plain. */
export default function PrivacyPage() {
  return (
    <main className="mx-auto w-full max-w-2xl px-4 py-10">
      <Link href="/" className="inline-block rounded-md" aria-label="OurDate home">
        <Logo height={36} alt="" />
      </Link>
      <h1 className="mt-6 text-3xl font-extrabold">Privacy policy</h1>
      <p className="mt-2 text-sm text-muted">Last updated: December 2026</p>

      <div className="mt-8 space-y-8 leading-relaxed [&_h2]:text-xl [&_h2]:font-bold [&_ul]:mt-2 [&_ul]:list-disc [&_ul]:space-y-1 [&_ul]:pl-5">
        <section>
          <h2>The short version</h2>
          <ul>
            <li>Your partner sees your favorites and want-to-go places.</li>
            <li>Your location is used only while the map is open. It is never stored.</li>
            <li>No analytics, no trackers, no ads. We don&apos;t sell or share your data.</li>
            <li>You can delete your account and all your data at any time.</li>
          </ul>
        </section>

        <section>
          <h2>What we store</h2>
          <ul>
            <li>
              Your profile: a display name and, if you sign in with Google, your Google profile photo.
            </li>
            <li>
              Your sign-in account: your email address, kept by our authentication provider so you can
              sign in.
            </li>
            <li>
              What you add: places you favorite or want to go to, visits with their ratings and notes,
              and dates you plan.
            </li>
          </ul>
        </section>

        <section>
          <h2>Who sees what</h2>
          <ul>
            <li>
              Your partner, once you form a couple, sees your favorites and want-to-go places,
              including ones you added before you became a couple, plus your joint visits and shared
              dates.
            </li>
            <li>Your partner never sees your solo visits.</li>
            <li>Nobody else sees your data.</li>
          </ul>
        </section>

        <section>
          <h2>Location</h2>
          <p>
            If you allow it, your browser shares your location with the app while the map is open, so
            the map can show where you are. We never store it, and we stop using it when you close the
            map.
          </p>
        </section>

        <section>
          <h2>Cookies and tracking</h2>
          <p>
            We use one kind of cookie: the one that keeps you signed in. There are no analytics,
            advertising or tracking cookies or scripts.
          </p>
        </section>

        <section>
          <h2>Services we rely on</h2>
          <ul>
            <li>Supabase: sign-in and our database.</li>
            <li>Vercel and Render: hosting for the website and the API.</li>
            <li>Google: only if you choose to sign in with Google.</li>
            <li>OpenStreetMap-based map tiles: your browser downloads map images from the tile provider.</li>
          </ul>
        </section>

        <section>
          <h2>Leaving a couple and deleting your account</h2>
          <p>
            You can leave a couple at any time. Each of you keeps your own data, and your partner stops
            seeing yours. To delete everything, go to Me, then &quot;Delete my account and data&quot;. You
            leave your couple first, then your profile, everything you added and your sign-in account
            are erased. This can&apos;t be undone.
          </p>
        </section>
      </div>
    </main>
  );
}
