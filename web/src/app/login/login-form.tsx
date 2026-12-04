"use client";

import { useRouter, useSearchParams } from "next/navigation";
import { useEffect, useState, type FormEvent } from "react";
import { signInWithPassword, signUpWithPassword } from "@/lib/auth/actions";
import { safeNextPath } from "@/lib/auth/paths";
import { getAccessToken } from "@/lib/auth/session";
import { withBasePath } from "@/lib/routes";
import { Button } from "@/components/ui/button";
import { Input, Label } from "@/components/ui/input";

type Mode = "signIn" | "signUp";

type Status = { kind: "idle" } | { kind: "busy" } | { kind: "error"; message: string };

/** Matches the API (AuthService.PASSWORD_MIN_LENGTH). */
const MIN_PASSWORD_LENGTH = 8;

export function LoginForm() {
  const router = useRouter();
  const searchParams = useSearchParams();
  const next = safeNextPath(searchParams.get("next"));

  // Already signed in (e.g. an old /login bookmark): go straight on.
  useEffect(() => {
    if (getAccessToken()) router.replace(next);
  }, [router, next]);
  const [mode, setMode] = useState<Mode>("signIn");
  const [name, setName] = useState("");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [status, setStatus] = useState<Status>({ kind: "idle" });
  const busy = status.kind === "busy";
  const signingUp = mode === "signUp";

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const address = email.trim();
    if (!address || !password) return;
    setStatus({ kind: "busy" });
    try {
      const error = signingUp
        ? await signUpWithPassword(address, password, name.trim())
        : await signInWithPassword(address, password);
      if (error) {
        setStatus({ kind: "error", message: error });
        return;
      }
      // A full page load, so nothing cached from before signing in survives. The page stays busy
      // until then.
      window.location.assign(withBasePath(next));
    } catch {
      setStatus({ kind: "error", message: "Something went wrong. Try again." });
    }
  }

  function switchMode() {
    setMode(signingUp ? "signIn" : "signUp");
    setStatus({ kind: "idle" });
  }

  return (
    <div className="flex flex-col gap-6">
      {searchParams.get("deleted") && (
        <p role="status" className="rounded-card bg-surface p-4 text-center text-sm shadow-soft">
          Your account and data were deleted.
        </p>
      )}

      <form onSubmit={onSubmit} className="flex flex-col gap-3">
        {signingUp && (
          <>
            <Label htmlFor="name">Your name</Label>
            <Input
              id="name"
              autoComplete="name"
              maxLength={80}
              value={name}
              onChange={(event) => setName(event.target.value)}
              placeholder="Optional"
              className="mb-2 h-12 bg-surface hover:bg-raised"
            />
          </>
        )}
        <Label htmlFor="email">Email</Label>
        <Input
          id="email"
          type="email"
          autoComplete="email"
          required
          value={email}
          onChange={(event) => setEmail(event.target.value)}
          placeholder="you@example.com"
          className="h-12 bg-surface hover:bg-raised"
        />
        <Label htmlFor="password" className="mt-2">
          Password
        </Label>
        <Input
          id="password"
          type="password"
          autoComplete={signingUp ? "new-password" : "current-password"}
          required
          minLength={signingUp ? MIN_PASSWORD_LENGTH : undefined}
          maxLength={72}
          value={password}
          onChange={(event) => setPassword(event.target.value)}
          className="h-12 bg-surface hover:bg-raised"
        />
        {signingUp && (
          <p className="text-sm text-muted">At least {MIN_PASSWORD_LENGTH} characters.</p>
        )}
        <Button type="submit" size="lg" disabled={busy} className="mt-2">
          {signingUp ? "Create account" : "Sign in"}
        </Button>
      </form>

      {status.kind === "error" && (
        <p role="alert" className="text-sm text-danger-text">
          {status.message}
        </p>
      )}

      <p className="text-center text-sm text-muted">
        {signingUp ? "Already have an account?" : "New here?"}{" "}
        <Button variant="link" onClick={switchMode} disabled={busy}>
          {signingUp ? "Sign in" : "Create an account"}
        </Button>
      </p>
    </div>
  );
}
