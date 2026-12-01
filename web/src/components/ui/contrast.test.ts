// @vitest-environment node
import { readFileSync } from "node:fs";
import { resolve } from "node:path";
import { describe, expect, it } from "vitest";
import { AA, contrastRatio } from "@/lib/contrast";

/** The `:root` color tokens, read from globals.css so the test checks what ships. */
function tokens(): Record<string, string> {
  const css = readFileSync(resolve(process.cwd(), "src/app/globals.css"), "utf8");
  const root = /:root\s*{([^}]*)}/.exec(css)?.[1] ?? "";
  return Object.fromEntries(
    Array.from(root.matchAll(/--([\w-]+):\s*(#[0-9a-fA-F]{6})\s*;/g), (m) => [m[1], m[2]]),
  );
}

const SURFACES = ["background", "surface", "raised"] as const;

/** [foreground token, background token, minimum ratio, where it's used]. */
const PAIRS: [string, string, number, string][] = [
  ...SURFACES.flatMap((bg) => [
    ["foreground", bg, AA.text, "body text"] as [string, string, number, string],
    ["muted", bg, AA.text, "secondary text"] as [string, string, number, string],
    ["strong", bg, AA.text, "highest emphasis"] as [string, string, number, string],
    ["highlight", bg, AA.text, "links and selected text"] as [string, string, number, string],
    ["danger-text", bg, AA.text, "error and destructive text"] as [string, string, number, string],
    ["brand", bg, AA.ui, "brand icons, pins and the large wordmark"] as [string, string, number, string],
  ]),
  ["foreground", "raised-hover", AA.text, "text on hovered controls"],
  ["brand-foreground", "brand", AA.text, "primary button label"],
  ["highlight-foreground", "highlight", AA.text, "selected chip / pressed action label"],
  ["danger-foreground", "danger", AA.text, "destructive button label"],
  ["background", "foreground", AA.text, "light button label"],
  ["highlight", "background", AA.ui, "focus ring"],
  ["foreground", "brand", AA.ui, "switch knob on the brand track"],
];

describe("design tokens meet WCAG AA", () => {
  const t = tokens();

  it("defines every token the pairs use", () => {
    for (const [fg, bg] of PAIRS) {
      expect(t[fg], fg).toMatch(/^#/);
      expect(t[bg], bg).toMatch(/^#/);
    }
  });

  it.each(PAIRS)("%s on %s is at least %d:1 (%s)", (fg, bg, min) => {
    expect(contrastRatio(t[fg], t[bg])).toBeGreaterThanOrEqual(min);
  });

  it("keeps the destructive red distinct from the brand red", () => {
    expect(t.danger.toLowerCase()).not.toBe(t.brand.toLowerCase());
    expect(contrastRatio(t.danger, t.brand)).toBeGreaterThan(1.5);
  });

  it("computes known ratios", () => {
    expect(contrastRatio("#000000", "#ffffff")).toBeCloseTo(21, 5);
    expect(contrastRatio("#ffffff", "#ef4444")).toBeLessThan(AA.text);
  });
});
