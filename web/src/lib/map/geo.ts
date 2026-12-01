export type LatLon = { lat: number; lon: number };

export type BoundingBox = { south: number; west: number; north: number; east: number };

/** Grid the POI query box snaps to (outward), so small pans reuse the same query. */
const ROUND_STEP = 0.01;

/** Same tiling as the API (`PoiService`): 0.02° tiles, at most 25 per request. */
const TILE_DEGREES = 0.02;
const MAX_TILES = 25;

function clamp(value: number, min: number, max: number) {
  return Math.min(max, Math.max(min, value));
}

function fix(value: number) {
  return Math.round(value * 1e6) / 1e6;
}

/** The box snapped outward to a 0.01° grid and clamped to valid coordinates. */
export function roundBox(box: BoundingBox): BoundingBox {
  return {
    south: fix(clamp(Math.floor(box.south / ROUND_STEP) * ROUND_STEP, -90, 90)),
    west: fix(clamp(Math.floor(box.west / ROUND_STEP) * ROUND_STEP, -180, 180)),
    north: fix(clamp(Math.ceil(box.north / ROUND_STEP) * ROUND_STEP, -90, 90)),
    east: fix(clamp(Math.ceil(box.east / ROUND_STEP) * ROUND_STEP, -180, 180)),
  };
}

/** True when the API would answer `area_too_large` for this (rounded) box. */
export function isAreaTooLarge(box: BoundingBox): boolean {
  const r = roundBox(box);
  const tiles = (a: number, b: number) =>
    Math.floor(b / TILE_DEGREES) - Math.floor(a / TILE_DEGREES) + 1;
  return tiles(r.west, r.east) * tiles(r.south, r.north) > MAX_TILES;
}

/** São Paulo, used when NEXT_PUBLIC_DEFAULT_CENTER is missing or invalid. */
export const FALLBACK_CENTER: LatLon = { lat: -23.5505, lon: -46.6333 };

/** Parses `"lat,lon"` (e.g. `-23.5505,-46.6333`), falling back to São Paulo. */
export function parseCenter(value: string | undefined): LatLon {
  const parts = value?.split(",").map((p) => Number(p.trim()));
  if (
    parts?.length === 2 &&
    parts.every(Number.isFinite) &&
    Math.abs(parts[0]) <= 90 &&
    Math.abs(parts[1]) <= 180
  ) {
    return { lat: parts[0], lon: parts[1] };
  }
  return FALLBACK_CENTER;
}

/** Where the map opens when the browser's location is unknown (configurable per deploy). */
// Must be a literal `process.env.NEXT_PUBLIC_*` access so Next.js inlines it at build time.
export const DEFAULT_CENTER = parseCenter(process.env.NEXT_PUBLIC_DEFAULT_CENTER);

/** Basemap style (MapLibre style JSON URL). OpenFreeMap "dark": free, no key. */
export const MAP_STYLE_URL =
  process.env.NEXT_PUBLIC_MAP_STYLE_URL || "https://tiles.openfreemap.org/styles/dark";
