import Link from "next/link";
import { AuthGate } from "@/components/auth-gate";
import { UserBadge } from "@/components/user-badge";

/** Signed-in area. Signed-out visitors are sent to /login by src/proxy.ts. */
export default function AppLayout({ children }: LayoutProps<"/">) {
  return (
    <AuthGate>
      <header className="flex items-center justify-between px-4 py-3">
        <Link href="/" className="text-xl font-extrabold">
          Our<span className="text-brand">Date</span>
        </Link>
        <UserBadge />
      </header>
      <div className="flex flex-1 flex-col">{children}</div>
    </AuthGate>
  );
}
