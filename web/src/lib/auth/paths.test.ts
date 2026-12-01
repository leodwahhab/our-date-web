import { describe, expect, it } from "vitest";
import {
  authCallbackUrl,
  isPublicPath,
  loginUrlFor,
  safeNextPath,
} from "./paths";

describe("isPublicPath", () => {
  it.each(["/login", "/auth/callback", "/privacy"])("%s is public", (path) => {
    expect(isPublicPath(path)).toBe(true);
  });

  it.each(["/", "/me", "/loginx", "/privacy-other", "/dates"])(
    "%s needs a session",
    (path) => {
      expect(isPublicPath(path)).toBe(false);
    },
  );
});

describe("safeNextPath", () => {
  it("keeps same-site paths", () => {
    expect(safeNextPath("/me?tab=privacy")).toBe("/me?tab=privacy");
  });

  it.each([
    null,
    "",
    "https://evil.example",
    "//evil.example",
    "/\\evil.example",
    "/login",
    "/auth/callback",
  ])("falls back to home for %s", (next) => {
    expect(safeNextPath(next)).toBe("/");
  });
});

describe("loginUrlFor", () => {
  it("remembers where the user was going", () => {
    expect(loginUrlFor("/me")).toBe("/login?next=%2Fme");
  });

  it("omits next for the home page", () => {
    expect(loginUrlFor("/")).toBe("/login");
  });
});

describe("authCallbackUrl", () => {
  it("points at the callback route with a safe next", () => {
    expect(authCallbackUrl("http://localhost:3000", "/me")).toBe(
      "http://localhost:3000/auth/callback?next=%2Fme",
    );
    expect(authCallbackUrl("http://localhost:3000", "https://evil.example")).toBe(
      "http://localhost:3000/auth/callback",
    );
  });
});
