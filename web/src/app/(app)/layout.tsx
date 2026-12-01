import Link from "next/link";
import { AuthGate } from "@/components/auth-gate";
import { UserBadge } from "@/components/user-badge";

/** Signed-in area. Signed-out visitors are sent to /login by src/proxy.ts. */
export default function AppLayout({ children }: LayoutProps<"/">) {
  return (
    <AuthGate>
      <header className="flex items-center justify-between gap-4 px-4 py-3">
        <Link href="/" className="text-xl font-extrabold">
          Our<span className="text-brand">Date</span>
        </Link>
        <nav aria-label="Main" className="flex items-center gap-2">
          <Link href="/dates" className="rounded-full px-3 py-2 font-semibold hover:bg-surface">
            Dates
          </Link>
          <Link href="/us" className="rounded-full px-3 py-2 font-semibold hover:bg-surface">
            Us
          </Link>
          <UserBadge />
        </nav>
      </header>
      <div className="flex flex-1 flex-col">{children}</div>
    </AuthGate>
  );
}
