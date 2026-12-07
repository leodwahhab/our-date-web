/**
 * Which map the app shows. With a Google Maps browser key it is the Google map, which is also what
 * lets the API return Google places (Google's terms allow them only on a Google map). Without one
 * it is MapLibre with OpenStreetMap tiles, and places come from OpenStreetMap sources only.
 */
export type Basemap = "GOOGLE" | "OSM";

// Must be literal `process.env.NEXT_PUBLIC_*` accesses so Next.js inlines them at build time.
/** Browser key for the Maps JavaScript API. Restrict it to the site's address in Cloud console. */
export const GOOGLE_MAPS_API_KEY = (process.env.NEXT_PUBLIC_GOOGLE_MAPS_API_KEY ?? "").trim();

/**
 * Map ID (Cloud console > Map management), needed for our own HTML pins. `DEMO_MAP_ID` works
 * for development. Use the map style attached to it to hide Google's own business icons.
 */
export const GOOGLE_MAP_ID = (process.env.NEXT_PUBLIC_GOOGLE_MAP_ID ?? "").trim() || "DEMO_MAP_ID";

export function basemapFor(googleKey: string): Basemap {
  return googleKey ? "GOOGLE" : "OSM";
}

export const BASEMAP: Basemap = basemapFor(GOOGLE_MAPS_API_KEY);
