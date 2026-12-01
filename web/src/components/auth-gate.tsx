"use client";

import { useQueryClient } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { useEffect, type ReactNode } from "react";
import { setAccessTokenProvider } from "@/lib/api/client";
import { loginUrlFor } from "@/lib/auth/paths";
import { getAccessToken, getSupabaseBrowserClient } from "@/lib/supabase/client";

// Set on import, before any child component's query runs (child effects run before ours).
if (typeof window !== "undefined") setAccessTokenProvider(getAccessToken);

/**
 * Wraps signed-in pages. The proxy already redirects signed-out visitors; this also reacts
 * when the session ends in the open tab (sign-out, expiry, account deletion).
 */
export function AuthGate({ children }: { children: ReactNode }) {
  const router = useRouter();
  const queryClient = useQueryClient();

  useEffect(() => {
    const { data } = getSupabaseBrowserClient().auth.onAuthStateChange(
      (_event, session) => {
        if (!session) {
          queryClient.clear();
          router.replace(loginUrlFor(window.location.pathname + window.location.search));
        }
      },
    );
    return () => data.subscription.unsubscribe();
  }, [queryClient, router]);

  return children;
}
