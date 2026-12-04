import { describe, expect, it } from "vitest";
import { datePath, joinPath, withBasePath, withoutBasePath } from "./routes";

describe("routes without a base path", () => {
  it("leaves paths alone", () => {
    expect(withBasePath("/brand/logo.svg")).toBe("/brand/logo.svg");
    expect(withoutBasePath("/me")).toBe("/me");
  });

  it("puts ids in the query string", () => {
    expect(datePath("d 1")).toBe("/dates/view?id=d%201");
    expect(joinPath("K7M2QX9P")).toBe("/join?code=K7M2QX9P");
  });
});
