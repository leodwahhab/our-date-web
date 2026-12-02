import { BASE_PATH } from "@/lib/routes";

/**
 * The API access token, kept in a cookie and sent as `Authorization: Bearer`. The API is the only
 * judge of whether a token is valid; here it is only stored, read, and checked for expiry.
 *
 * Not httpOnly: the site is static, so only page scripts handle it. Like any token readable by
 * page scripts, an XSS bug could steal it. The cookie is scoped to the site's base path, so other
 * sites on the same GitHub Pages domain don't receive it.
 */
export const SESSION_COOKIE = "ourdate_session";

const COOKIE_PATH = BASE_PATH || "/";

/** The `exp` claim (seconds) of a JWT, without verifying it. */
export function tokenExpiry(token: string): number | null {
  const payload = token.split(".")[1];
  if (!payload) return null;
  try {
    const base64 = payload.replace(/-/g, "+").replace(/_/g, "/");
    const json = JSON.parse(atob(base64.padEnd(Math.ceil(base64.length / 4) * 4, "=")));
    return typeof json.exp === "number" ? json.exp : null;
  } catch {
    return null;
  }
}

/** True if the token looks usable: well-formed and not expired. Optimistic; the API decides. */
export function isTokenLive(token: string | undefined | null, nowMs = Date.now()): boolean {
  if (!token) return false;
  const exp = tokenExpiry(token);
  return exp !== null && exp * 1000 > nowMs;
}

function readCookie(): string | null {
  const prefix = `${SESSION_COOKIE}=`;
  const entry = document.cookie.split("; ").find((part) => part.startsWith(prefix));
  return entry ? decodeURIComponent(entry.slice(prefix.length)) : null;
}

/** The current access token, or null when signed out or expired. Browser only. */
export function getAccessToken(): string | null {
  const token = readCookie();
  return isTokenLive(token) ? token : null;
}

/** Stores the token until it expires. Browser only. */
export function saveSession(accessToken: string, expiresAt: string) {
  const secure = window.location.protocol === "https:" ? "; Secure" : "";
  document.cookie =
    `${SESSION_COOKIE}=${encodeURIComponent(accessToken)}; Path=${COOKIE_PATH}; ` +
    `Expires=${new Date(expiresAt).toUTCString()}; SameSite=Lax${secure}`;
}

/** Forgets the token in this browser. Browser only. */
export function clearSession() {
  document.cookie = `${SESSION_COOKIE}=; Path=${COOKIE_PATH}; Max-Age=0; SameSite=Lax`;
}
