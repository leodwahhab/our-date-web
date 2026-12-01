import { getSupabaseBrowserClient } from "@/lib/supabase/client";
import { authCallbackUrl } from "./paths";

/** Browser-side auth actions. Each one resolves to an error message, or null on success. */

export async function signInWithGoogle(next: string): Promise<string | null> {
  const { error } = await getSupabaseBrowserClient().auth.signInWithOAuth({
    provider: "google",
    options: { redirectTo: authCallbackUrl(window.location.origin, next) },
  });
  // On success the browser is already navigating to Google.
  return error ? error.message : null;
}

export async function sendMagicLink(
  email: string,
  next: string,
): Promise<string | null> {
  const { error } = await getSupabaseBrowserClient().auth.signInWithOtp({
    email,
    options: { emailRedirectTo: authCallbackUrl(window.location.origin, next) },
  });
  return error ? error.message : null;
}

/** Ends the session in this browser. Callers then navigate to /login. */
export async function signOut(): Promise<void> {
  await getSupabaseBrowserClient().auth.signOut();
}
