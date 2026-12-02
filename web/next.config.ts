import type { NextConfig } from "next";

/**
 * A static export (`out/`), deployed to GitHub Pages by .github/workflows/web.yml. Everything runs
 * in the browser: no server, no proxy, no route handlers. NEXT_PUBLIC_BASE_PATH is the Pages
 * sub-path (`/<repo>`), empty locally and on a custom domain.
 */
const basePath = (process.env.NEXT_PUBLIC_BASE_PATH ?? "").replace(/\/+$/, "");

const nextConfig: NextConfig = {
  output: "export",
  basePath: basePath || undefined,
  // The dev-tools badge sits over the bottom tab bar, so the e2e smoke test hides it.
  devIndicators: process.env.NEXT_E2E === "1" ? false : undefined,
  turbopack: {
    rules: {
      "*.css": {
        loaders: ["@tailwindcss/turbopack"],
        as: "*.css",
      },
    },
  },
};

export default nextConfig;
