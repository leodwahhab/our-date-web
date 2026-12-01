import { AuthGate } from "@/components/auth-gate";
import { AppShell } from "@/components/nav/app-shell";

/** Signed-in area. Signed-out visitors are sent to /login by src/proxy.ts. */
export default function AppLayout({ children }: LayoutProps<"/">) {
  return (
    <AuthGate>
      <AppShell>{children}</AppShell>
    </AuthGate>
  );
}
