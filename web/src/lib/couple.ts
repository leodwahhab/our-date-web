"use client";

import {
  useMutation,
  useQuery,
  useQueryClient,
  type QueryClient,
} from "@tanstack/react-query";
import { api } from "@/lib/api/client";
import { expectOk, problemCode, unwrap } from "@/lib/api/errors";
import type { components } from "@/lib/api/schema";
import { joinPath, withBasePath } from "@/lib/routes";

export type Couple = components["schemas"]["CoupleResponse"];
export type Invite = components["schemas"]["InviteResponse"];
export type Partner = components["schemas"]["PartnerResponse"];
export type InvitePreview = components["schemas"]["InvitePreviewResponse"];

export const coupleQueryKey = ["couple"] as const;

/** Error codes from the API (`CoupleErrors.java`). */
export const COUPLE_ERRORS = {
  notInCouple: "not_in_couple",
  alreadyInCouple: "already_in_couple",
  alreadyInThisCouple: "already_in_this_couple",
  inviteNotFound: "invite_not_found",
  inviteExpired: "invite_expired",
  coupleFull: "couple_full",
} as const;

const MESSAGES: Record<string, string> = {
  [COUPLE_ERRORS.notInCouple]: "You're not in a couple right now.",
  [COUPLE_ERRORS.alreadyInCouple]:
    "Leave your current couple first. You can be in one couple at a time.",
  [COUPLE_ERRORS.alreadyInThisCouple]:
    "That's our own invite! Send it to your partner so they can join.",
  [COUPLE_ERRORS.inviteNotFound]:
    "We couldn't find that invite. It may have been used already or replaced by a new one. Ask your partner for a fresh link.",
  [COUPLE_ERRORS.inviteExpired]:
    "This invite has expired (invites last 7 days). Ask your partner to make a new one.",
  [COUPLE_ERRORS.coupleFull]: "This couple already has two people.",
};

/** Friendly microcopy for a failed couple request. */
export function coupleErrorMessage(error: unknown): string {
  const code = problemCode(error);
  return (code && MESSAGES[code]) || "Something went wrong. Please try again.";
}

/** `K7M2QX9P` -> `K7M2-QX9P`, easier to read aloud and type. */
export function formatInviteCode(code: string): string {
  return code.length === 8 ? `${code.slice(0, 4)}-${code.slice(4)}` : code;
}

/** Canonical code from what someone typed: no spaces or dashes, upper case. */
export function normalizeInviteCode(input: string): string {
  return input.replace(/[\s-]/g, "").toUpperCase();
}

export function inviteLink(origin: string, code: string): string {
  return `${origin}${withBasePath(joinPath(code))}`;
}

/** The caller's couple, or `null` when solo (GET /api/couple answers 404 not_in_couple). */
export function useMyCouple() {
  return useQuery({
    queryKey: coupleQueryKey,
    queryFn: async (): Promise<Couple | null> => {
      try {
        return await unwrap(api.GET("/api/couple"));
      } catch (error) {
        if (problemCode(error) === COUPLE_ERRORS.notInCouple) return null;
        throw error;
      }
    },
  });
}

export function useCreateCouple() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: () => unwrap(api.POST("/api/couple")),
    onSuccess: (couple) => queryClient.setQueryData(coupleQueryKey, couple),
  });
}

/** New 7-day code; the old one stops working. */
export function useRegenerateInvite() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: () => unwrap(api.POST("/api/couple/invite")),
    onSuccess: (couple) => queryClient.setQueryData(coupleQueryKey, couple),
  });
}

/** Who sent an invite. Fails with the same codes as joining, so the page can explain early. */
export function useInvitePreview(code: string) {
  return useQuery({
    queryKey: ["invite", code],
    queryFn: () =>
      unwrap(api.GET("/api/invites/{code}", { params: { path: { code } } })),
    retry: false,
    refetchOnWindowFocus: false,
  });
}

export function useJoinCouple() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (code: string) =>
      unwrap(api.POST("/api/couple/join", { body: { code } })),
    onSuccess: (couple) => {
      queryClient.setQueryData(coupleQueryKey, couple);
      void invalidateSharedViews(queryClient);
    },
  });
}

/**
 * POST /api/couple/leave: ends the couple for both people. Each keeps their own data; the
 * partner's data disappears from view.
 */
export function useLeaveCouple(options: { onLeft?: () => void } = {}) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: () => expectOk(api.POST("/api/couple/leave")),
    onSuccess: () => {
      // Before the couple query empties, which unmounts the leave UI.
      options.onLeft?.();
      queryClient.setQueryData(coupleQueryKey, null);
      void invalidateSharedViews(queryClient);
    },
  });
}

/** Partner-dependent data (their places, our dates) lives in other queries: refetch them all. */
function invalidateSharedViews(queryClient: QueryClient) {
  return queryClient.invalidateQueries({
    predicate: (query) => query.queryKey[0] !== coupleQueryKey[0],
  });
}
