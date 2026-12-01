import type { Metadata } from "next";
import Link from "next/link";
import { Suspense } from "react";
import { Logo } from "@/components/logo";
import { LoadingState } from "@/components/ui/states";
import { LoginForm } from "./login-form";

export const metadata: Metadata = { title: "Sign in · OurDate" };

export default function LoginPage() {
  return (
    <main className="mx-auto flex w-full max-w-sm flex-1 flex-col justify-center gap-8 px-4 py-12">
      <header className="text-center">
        <h1 className="flex justify-center">
          <Logo height={60} />
        </h1>
        <p className="mt-2 text-muted">Plan dates together on our map.</p>
      </header>

      <Suspense fallback={<LoadingState label="Loading sign-in options" height="h-64" />}>
        <LoginForm />
      </Suspense>

      <p className="text-center text-sm text-muted">
        No trackers, no ads. Read our{" "}
        <Link
          href="/privacy"
          className="font-semibold text-foreground underline underline-offset-4"
        >
          privacy policy
        </Link>
        .
      </p>
    </main>
  );
}
