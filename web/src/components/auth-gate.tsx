"use client";

import { useQueryClient } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { useEffect, type ReactNode } from "react";
import { setAccessTokenProvider, setUnauthorizedHandler } from "@/lib/api/client";
import { loginUrlFor } from "@/lib/auth/paths";
import { clearSession, getAccessToken } from "@/lib/auth/session";

// Set on import, before any child component's query runs (child effects run before ours).
if (typeof window !== "undefined") setAccessTokenProvider(getAccessToken);

/**
 * Wraps signed-in pages. The proxy already redirects signed-out visitors; this also reacts
 * when the API rejects the token in the open tab (expired, or the account was deleted).
 */
export function AuthGate({ children }: { children: ReactNode }) {
  const router = useRouter();
  const queryClient = useQueryClient();

  useEffect(() => {
    setUnauthorizedHandler(() => {
      clearSession();
      queryClient.clear();
      router.replace(loginUrlFor(window.location.pathname + window.location.search));
    });
    return () => setUnauthorizedHandler(null);
  }, [queryClient, router]);

  return children;
}
