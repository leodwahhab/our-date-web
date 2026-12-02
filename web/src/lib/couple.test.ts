import { describe, expect, it } from "vitest";
import { ApiError } from "@/lib/api/errors";
import {
  coupleErrorMessage,
  formatInviteCode,
  inviteLink,
  normalizeInviteCode,
} from "./couple";

describe("invite codes", () => {
  it("formats and normalizes", () => {
    expect(formatInviteCode("K7M2QX9P")).toBe("K7M2-QX9P");
    expect(normalizeInviteCode(" k7m2-qx9p ")).toBe("K7M2QX9P");
    expect(inviteLink("https://ourdate.app", "K7M2QX9P")).toBe("https://ourdate.app/join?code=K7M2QX9P");
  });
});

describe("coupleErrorMessage", () => {
  it("maps API codes to microcopy", () => {
    expect(coupleErrorMessage(new ApiError(409, { code: "already_in_couple" }))).toMatch(
      /^Leave your current couple first/,
    );
    expect(coupleErrorMessage(new ApiError(410, { code: "invite_expired" }))).toMatch(/expired/);
  });

  it("falls back for anything else", () => {
    expect(coupleErrorMessage(new ApiError(500))).toBe("Something went wrong. Please try again.");
    expect(coupleErrorMessage(new Error("offline"))).toBe("Something went wrong. Please try again.");
  });
});
