import { api } from "@/lib/api/client";
import { problemCode, ApiError } from "@/lib/api/errors";
import { clearSession, saveSession } from "./session";

/** Browser-side auth actions, all against our API. Each resolves to an error message, or null. */

const MESSAGES: Record<string, string> = {
  invalid_credentials: "Wrong email or password.",
  email_taken: "An account with this email already exists. Sign in instead.",
  too_many_attempts: "Too many failed sign-ins. Wait a few minutes and try again.",
  password_too_long: "That password is too long. Use at most 72 characters.",
};

function messageFor(status: number, error: unknown): string {
  const code = problemCode(new ApiError(status, error));
  if (code && MESSAGES[code]) return MESSAGES[code];
  if (status === 400) return "Check your email and password (at least 8 characters).";
  return "Something went wrong. Try again.";
}

type TokenResult = {
  data?: { accessToken: string; expiresAt: string };
  error?: unknown;
  response: Response;
};

function finish({ data, error, response }: TokenResult): string | null {
  if (!response.ok || !data) return messageFor(response.status, error);
  saveSession(data.accessToken, data.expiresAt);
  return null;
}

export async function signInWithPassword(
  email: string,
  password: string,
): Promise<string | null> {
  return finish(await api.POST("/api/auth/login", { body: { email, password } }));
}

export async function signUpWithPassword(
  email: string,
  password: string,
  displayName?: string,
): Promise<string | null> {
  return finish(
    await api.POST("/api/auth/signup", {
      body: { email, password, displayName: displayName || undefined },
    }),
  );
}

/** Ends the session in this browser. Callers then navigate to /login. */
export async function signOut(): Promise<void> {
  clearSession();
}
