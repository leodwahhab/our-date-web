"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { api } from "@/lib/api/client";
import { unwrap } from "@/lib/api/errors";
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
