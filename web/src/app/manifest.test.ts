// @vitest-environment node
import { existsSync } from "node:fs";
import { resolve } from "node:path";
import { describe, expect, it } from "vitest";
import manifest from "./manifest";

describe("web app manifest", () => {
  const m = manifest();

  it("is installable: name, start url, standalone, theme color", () => {
    expect(m.name).toBe("OurDate");
    expect(m.start_url).toBe("/");
    expect(m.display).toBe("standalone");
    expect(m.theme_color).toBe("#1c1d21");
  });

  it("lists 192 and 512 icons plus a maskable one, and every file exists", () => {
    const sizes = m.icons?.map((i) => i.sizes);
    expect(sizes).toEqual(expect.arrayContaining(["192x192", "512x512"]));
    expect(m.icons?.some((i) => i.purpose === "maskable")).toBe(true);
    for (const icon of m.icons ?? []) {
      expect(existsSync(resolve(process.cwd(), "public", icon.src.slice(1))), icon.src).toBe(true);
    }
  });
});
