"use client";

import { useSearchParams } from "next/navigation";
import { useState, type FormEvent } from "react";
import { sendMagicLink, signInWithGoogle } from "@/lib/auth/actions";
import { safeNextPath } from "@/lib/auth/paths";

type Status =
  | { kind: "idle" }
  | { kind: "busy" }
  | { kind: "sent"; email: string }
  | { kind: "error"; message: string };

const CALLBACK_ERROR =
  "That sign-in link didn't work. It may have expired or been opened in another browser. Try again.";

export function LoginForm() {
  const searchParams = useSearchParams();
  const next = safeNextPath(searchParams.get("next"));
  const [email, setEmail] = useState("");
  const [status, setStatus] = useState<Status>(() =>
    searchParams.get("error")
      ? { kind: "error", message: CALLBACK_ERROR }
      : { kind: "idle" },
  );
  const busy = status.kind === "busy";

  async function run(action: () => Promise<string | null>, onSuccess?: () => void) {
    setStatus({ kind: "busy" });
    try {
      const error = await action();
      if (error) setStatus({ kind: "error", message: error });
      else if (onSuccess) onSuccess();
    } catch {
      setStatus({ kind: "error", message: "Something went wrong. Try again." });
    }
  }

  function onGoogle() {
    // On success the page navigates away, so the button stays busy.
    void run(() => signInWithGoogle(next));
  }

  function onEmail(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const address = email.trim();
    if (!address) return;
    void run(
      () => sendMagicLink(address, next),
      () => setStatus({ kind: "sent", email: address }),
    );
  }

  if (status.kind === "sent") {
    return (
      <div role="status" className="rounded-2xl bg-surface p-6 text-center">
        <h2 className="text-lg font-bold">Check your email</h2>
        <p className="mt-2 text-muted">
          We sent a sign-in link to{" "}
          <span className="font-semibold text-foreground">{status.email}</span>.
          Open it on this device to continue.
        </p>
        <button
          type="button"
          className="mt-4 text-sm font-semibold text-highlight underline-offset-4 hover:underline"
          onClick={() => setStatus({ kind: "idle" })}
        >
          Use a different email
        </button>
      </div>
    );
  }

  return (
    <div className="flex flex-col gap-6">
      {searchParams.get("deleted") && (
        <p role="status" className="rounded-2xl bg-surface p-4 text-center text-sm">
          Your account and data were deleted.
        </p>
      )}
      <button
        type="button"
        onClick={onGoogle}
        disabled={busy}
        className="flex h-12 items-center justify-center gap-3 rounded-full bg-foreground px-6 font-bold text-background transition-opacity duration-200 hover:opacity-90 disabled:opacity-60"
      >
        <GoogleIcon />
        Continue with Google
      </button>

      <div className="flex items-center gap-3 text-sm text-muted" aria-hidden="true">
        <span className="h-px flex-1 bg-raised" />
        or
        <span className="h-px flex-1 bg-raised" />
      </div>

      <form onSubmit={onEmail} className="flex flex-col gap-3">
        <label htmlFor="email" className="text-sm font-semibold">
          Email
        </label>
        <input
          id="email"
          type="email"
          autoComplete="email"
          required
          value={email}
          onChange={(event) => setEmail(event.target.value)}
          placeholder="you@example.com"
          className="h-12 rounded-2xl bg-surface px-4 text-foreground placeholder:text-muted"
        />
        <button
          type="submit"
          disabled={busy}
          className="h-12 rounded-full bg-brand px-6 font-extrabold text-brand-foreground transition-opacity duration-200 hover:opacity-90 disabled:opacity-60"
        >
          Email me a sign-in link
        </button>
      </form>

      {status.kind === "error" && (
        <p role="alert" className="text-sm text-danger-text">
          {status.message}
        </p>
      )}
    </div>
  );
}

function GoogleIcon() {
  return (
    <svg aria-hidden="true" width="18" height="18" viewBox="0 0 48 48">
      <path
        fill="#FFC107"
        d="M43.6 20.1H42V20H24v8h11.3C33.7 32.7 29.2 36 24 36c-6.6 0-12-5.4-12-12s5.4-12 12-12c3.1 0 5.8 1.2 7.9 3.1l5.7-5.7C34 6.1 29.3 4 24 4 12.9 4 4 12.9 4 24s8.9 20 20 20 20-8.9 20-20c0-1.3-.1-2.6-.4-3.9z"
      />
      <path
        fill="#FF3D00"
        d="m6.3 14.7 6.6 4.8C14.7 15.1 19 12 24 12c3.1 0 5.8 1.2 7.9 3.1l5.7-5.7C34 6.1 29.3 4 24 4 16.3 4 9.7 8.3 6.3 14.7z"
      />
      <path
        fill="#4CAF50"
        d="M24 44c5.2 0 9.9-2 13.4-5.2l-6.2-5.2C29.2 35.1 26.7 36 24 36c-5.2 0-9.6-3.3-11.3-8l-6.5 5C9.5 39.6 16.2 44 24 44z"
      />
      <path
        fill="#1976D2"
        d="M43.6 20.1H42V20H24v8h11.3c-.8 2.2-2.2 4.2-4.1 5.6l6.2 5.2C37 39.2 44 34 44 24c0-1.3-.1-2.6-.4-3.9z"
      />
    </svg>
  );
}
