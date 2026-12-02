import { NextResponse, type NextRequest } from "next/server";
import {
  isPublicPath,
  LOGIN_PATH,
  loginUrlFor,
  safeNextPath,
} from "@/lib/auth/paths";
import { isTokenLive, SESSION_COOKIE } from "@/lib/auth/session";

/**
 * Gates app pages on the session cookie: signed-out visitors go to /login, signed-in visitors
 * skip it. An optimistic check (the token's expiry, not its signature); the API validates the
 * token on every call, and AuthGate signs the user out when it doesn't.
 */
export function proxy(request: NextRequest) {
  const token = request.cookies.get(SESSION_COOKIE)?.value;
  const signedIn = isTokenLive(token);
  const { pathname, search } = request.nextUrl;

  if (!signedIn && !isPublicPath(pathname)) {
    const redirect = NextResponse.redirect(new URL(loginUrlFor(pathname + search), request.url));
    if (token) redirect.cookies.delete(SESSION_COOKIE);
    return redirect;
  }
  if (signedIn && pathname === LOGIN_PATH) {
    const next = safeNextPath(request.nextUrl.searchParams.get("next"));
    return NextResponse.redirect(new URL(next, request.url));
  }
  return NextResponse.next();
}

export const config = {
  matcher: [
    // Every page except Next.js internals and static files.
    "/((?!_next/static|_next/image|favicon.ico|.*\\.(?:svg|png|jpg|jpeg|gif|webp|ico|txt|xml|webmanifest|mjs)$).*)",
  ],
};
