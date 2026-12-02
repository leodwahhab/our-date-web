"use client";

import { useQueryClient } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { useEffect, useSyncExternalStore, type ReactNode } from "react";
import { setAccessTokenProvider, setUnauthorizedHandler } from "@/lib/api/client";
import { loginUrlFor } from "@/lib/auth/paths";
import { clearSession, getAccessToken } from "@/lib/auth/session";
import { withoutBasePath } from "@/lib/routes";

// Set on import, before any child component's query runs (child effects run before ours).
if (typeof window !== "undefined") setAccessTokenProvider(getAccessToken);

const noSubscription = () => () => {};

/** Where the browser is, as an app path with its query: what /login should return to. */
function currentLoginUrl(): string {
  return loginUrlFor(withoutBasePath(window.location.pathname) + window.location.search);
}

/**
 * Wraps signed-in pages. The site is static, so this is the gate: without a live session cookie
 * it renders nothing and sends the visitor to /login. It also reacts when the API rejects the
 * token in the open tab (expired, or the account was deleted).
 */
export function AuthGate({ children }: { children: ReactNode }) {
  const router = useRouter();
  const queryClient = useQueryClient();
  // False in the prerendered HTML: nothing private is in it, and the browser decides.
  const signedIn = useSyncExternalStore(
    noSubscription,
    () => getAccessToken() !== null,
    () => false,
  );

  useEffect(() => {
    // Read the cookie here, not `signedIn`: on a page load the first (hydration) render uses the
    // prerendered value, false, even when signed in.
    if (!getAccessToken()) router.replace(currentLoginUrl());
  }, [signedIn, router]);

  useEffect(() => {
    setUnauthorizedHandler(() => {
      clearSession();
      queryClient.clear();
      router.replace(currentLoginUrl());
    });
    return () => setUnauthorizedHandler(null);
  }, [queryClient, router]);

  return signedIn ? children : null;
}
