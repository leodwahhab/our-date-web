export const LOGIN_PATH = "/login";
export const AUTH_CALLBACK_PATH = "/auth/callback";
export const HOME_PATH = "/";

/** Pages anyone can open. Everything else needs a session (see src/proxy.ts). */
const PUBLIC_PREFIXES = [LOGIN_PATH, "/auth", "/privacy"];

export function isPublicPath(pathname: string): boolean {
  return PUBLIC_PREFIXES.some(
    (prefix) => pathname === prefix || pathname.startsWith(`${prefix}/`),
  );
}

/**
 * Where to go after signing in. Only same-site paths are allowed, so a crafted
 * `?next=https://evil.example` link can't turn the login into an open redirect.
 */
export function safeNextPath(next: string | null | undefined): string {
  if (
    !next ||
    !next.startsWith("/") ||
    next.startsWith("//") ||
    next.includes("\\") ||
    next.startsWith(LOGIN_PATH) ||
    next.startsWith("/auth")
  ) {
    return HOME_PATH;
  }
  return next;
}

/** `/login?next=...` for a page the user tried to open while signed out. */
export function loginUrlFor(pathWithSearch: string): string {
  const next = safeNextPath(pathWithSearch);
  return next === HOME_PATH
    ? LOGIN_PATH
    : `${LOGIN_PATH}?next=${encodeURIComponent(next)}`;
}

/** The URL Supabase sends the user back to after Google or the magic link. */
export function authCallbackUrl(origin: string, next: string): string {
  const url = new URL(AUTH_CALLBACK_PATH, origin);
  const safe = safeNextPath(next);
  if (safe !== HOME_PATH) url.searchParams.set("next", safe);
  return url.toString();
}
