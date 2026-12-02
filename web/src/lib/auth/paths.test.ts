import { describe, expect, it } from "vitest";
import { isPublicPath, loginUrlFor, safeNextPath } from "./paths";

describe("isPublicPath", () => {
  it.each(["/login", "/privacy"])("%s is public", (path) => {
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
