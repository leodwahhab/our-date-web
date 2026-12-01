import { createServerClient } from "@supabase/ssr";
import type { EmailOtpType } from "@supabase/supabase-js";
import { NextResponse, type NextRequest } from "next/server";
import { LOGIN_PATH, safeNextPath } from "@/lib/auth/paths";
import { supabaseEnv } from "@/lib/supabase/env";

/**
 * Supabase sends the user here after Google sign-in or a magic link. Exchanges the one-time
 * code (PKCE) for a session cookie, then continues to `next`.
 */
export async function GET(request: NextRequest) {
  const { searchParams } = request.nextUrl;
  const next = safeNextPath(searchParams.get("next"));
  const code = searchParams.get("code");
  const tokenHash = searchParams.get("token_hash");
  const type = searchParams.get("type") as EmailOtpType | null;

  const success = NextResponse.redirect(new URL(next, request.url));
  const { url, anonKey } = supabaseEnv();
  const supabase = createServerClient(url, anonKey, {
    cookies: {
      getAll() {
        return request.cookies.getAll();
      },
      setAll(cookiesToSet, headers) {
        cookiesToSet.forEach(({ name, value, options }) =>
          success.cookies.set(name, value, options),
        );
        Object.entries(headers).forEach(([key, value]) =>
          success.headers.set(key, value),
        );
      },
    },
  });

  let ok = false;
  if (code) {
    ok = !(await supabase.auth.exchangeCodeForSession(code)).error;
  } else if (tokenHash && type) {
    // Custom email templates may link with a token hash instead of a code.
    ok = !(await supabase.auth.verifyOtp({ type, token_hash: tokenHash })).error;
  }

  if (ok) return success;
  return NextResponse.redirect(new URL(`${LOGIN_PATH}?error=callback`, request.url));
}
