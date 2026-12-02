export const LOGIN_PATH = "/login";
export const HOME_PATH = "/";

/** Pages anyone can open. Everything else needs a session (see src/proxy.ts). */
const PUBLIC_PREFIXES = [LOGIN_PATH, "/privacy"];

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
    next.startsWith(LOGIN_PATH)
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
