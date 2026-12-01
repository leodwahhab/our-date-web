import type { NextConfig } from "next";

const nextConfig: NextConfig = {
  // The dev-tools badge sits over the bottom tab bar, so the e2e smoke test hides it.
  devIndicators: process.env.NEXT_E2E === "1" ? false : undefined,
  cacheComponents: true,
  partialPrefetching: true,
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
