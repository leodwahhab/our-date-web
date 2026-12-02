/**
 * The site is a static export served under a sub-path on GitHub Pages
 * (`https://<owner>.github.io/<repo>`), set at build time by NEXT_PUBLIC_BASE_PATH ("" locally).
 * <Link> and the router add it themselves; raw URLs (img src, window.location, cookies,
 * invite links) go through withBasePath.
 */
// Must be a literal `process.env.NEXT_PUBLIC_*` access so Next.js inlines it at build time.
export const BASE_PATH = (process.env.NEXT_PUBLIC_BASE_PATH ?? "").replace(/\/+$/, "");

/** `/brand/logo.svg` -> `/our-date-web/brand/logo.svg` on GitHub Pages. */
export function withBasePath(path: string): string {
  return `${BASE_PATH}${path}`;
}

/** The app path of a browser pathname (the inverse of withBasePath). */
export function withoutBasePath(pathname: string): string {
  if (!BASE_PATH) return pathname;
  if (pathname === BASE_PATH) return "/";
  return pathname.startsWith(`${BASE_PATH}/`) ? pathname.slice(BASE_PATH.length) : pathname;
}

// A static export has no server to render unknown ids, so ids travel in the query string.

/** A saved date's page. */
export function datePath(id: string): string {
  return `/dates/view?id=${encodeURIComponent(id)}`;
}

/** The invite landing for a code. */
export function joinPath(code: string): string {
  return `/join?code=${encodeURIComponent(code)}`;
}
