import type { MetadataRoute } from "next";

/**
 * Web app manifest: installable, dark, opens on our map. Online only on purpose: there is no
 * service worker, so nothing (data or pages) is cached for offline use.
 */
export default function manifest(): MetadataRoute.Manifest {
  return {
    id: "/",
    name: "OurDate",
    short_name: "OurDate",
    description: "Plan dates together on our map.",
    start_url: "/",
    scope: "/",
    display: "standalone",
    background_color: "#1c1d21",
    theme_color: "#1c1d21",
    categories: ["lifestyle", "travel"],
    icons: [
      { src: "/brand/icon.svg", sizes: "any", type: "image/svg+xml", purpose: "any" },
      { src: "/icons/icon-192.png", sizes: "192x192", type: "image/png", purpose: "any" },
      { src: "/icons/icon-512.png", sizes: "512x512", type: "image/png", purpose: "any" },
      { src: "/icons/maskable-512.png", sizes: "512x512", type: "image/png", purpose: "maskable" },
    ],
  };
}
