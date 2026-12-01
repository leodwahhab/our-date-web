import { extendTailwindMerge } from "tailwind-merge";

/** tailwind-merge that knows our own tokens (globals.css), so `shadow-soft` isn't read as a color. */
const merge = extendTailwindMerge({
  extend: {
    theme: {
      shadow: ["soft", "float", "sheet"],
      radius: ["card", "sheet"],
    },
  },
});

/** Joins class names; later Tailwind classes win over earlier conflicting ones. */
export function cn(...classes: (string | false | null | undefined)[]): string {
  return merge(classes.filter(Boolean).join(" "));
}
