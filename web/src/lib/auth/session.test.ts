import { describe, expect, it } from "vitest";
import { isTokenLive, tokenExpiry } from "./session";

function jwt(payload: object): string {
  const encode = (value: object) =>
    btoa(JSON.stringify(value)).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
  return `${encode({ alg: "HS256", typ: "JWT" })}.${encode(payload)}.signature`;
}

describe("tokenExpiry", () => {
  it("reads the exp claim", () => {
    expect(tokenExpiry(jwt({ sub: "u1", exp: 1_900_000_000 }))).toBe(1_900_000_000);
  });

  it.each(["", "not-a-jwt", "a.%%%.c", jwt({ sub: "u1" })])("is null for %s", (token) => {
    expect(tokenExpiry(token)).toBeNull();
  });
});

describe("isTokenLive", () => {
  const now = 1_800_000_000_000;

  it("accepts a token that has not expired", () => {
    expect(isTokenLive(jwt({ exp: now / 1000 + 60 }), now)).toBe(true);
  });

  it("rejects an expired, missing or malformed token", () => {
    expect(isTokenLive(jwt({ exp: now / 1000 - 1 }), now)).toBe(false);
    expect(isTokenLive(undefined, now)).toBe(false);
    expect(isTokenLive("garbage", now)).toBe(false);
  });
});
