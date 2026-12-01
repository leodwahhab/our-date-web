"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { api } from "@/lib/api/client";
import { expectOk, unwrap } from "@/lib/api/errors";
import { signOut } from "@/lib/auth/actions";
import type { components } from "@/lib/api/schema";

export type Me = components["schemas"]["MeResponse"];

export const meQueryKey = ["me"] as const;

/** The signed-in user's profile (GET /api/me). The first call provisions the user. */
export function useMe() {
  return useQuery({
    queryKey: meQueryKey,
    queryFn: () => unwrap(api.GET("/api/me")),
  });
}

export function useUpdateDisplayName() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (displayName: string) =>
      unwrap(api.PATCH("/api/me", { body: { displayName } })),
    onSuccess: (me) => queryClient.setQueryData(meQueryKey, me),
  });
}

/**
 * DELETE /api/me: leaves the couple, erases the user's data and sign-in account, then signs
 * out in this browser. The caller navigates away on success.
 */
export function useDeleteAccount() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async () => {
      await expectOk(api.DELETE("/api/me"));
      await signOut();
      queryClient.clear();
    },
  });
}
