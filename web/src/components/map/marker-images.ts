import type { Map as MapLibreMap } from "maplibre-gl";
import type { MarkerKind } from "@/lib/map/features";
import type { PlaceCategory } from "@/lib/places";
import { ICON_PATHS, categoryIcon, type IconName } from "./icons";

/**
 * Marker artwork as SVG, the single source for the map (loaded as MapLibre images) and the
 * legend. Each kind differs in shape and glyph, not only in colour (plan-ux section 5):
 * circle + heart, circle + bookmark, filled pin + heart, outline pin + calendar, dashed pin +
 * check, small grey disc + category glyph.
 */
const C = {
  background: "#1c1d21",
  surface: "#26282d",
  raised: "#2f3238",
  foreground: "#f4f1ec",
  muted: "#a1a1aa",
  glyph: "#d4d4d8",
  brand: "#ef4444",
  highlight: "#fbbf24",
};

const PIN = "M18 42C18 42 4 28.5 4 17a14 14 0 0 1 28 0C32 28.5 18 42 18 42z";

function glyph(name: IconName, x: number, y: number, size: number, color: string, fill = false) {
  const scale = size / 24;
  return `<g transform="translate(${x} ${y}) scale(${scale})"><path d="${ICON_PATHS[name]}" fill="${
    fill ? color : "none"
  }" stroke="${color}" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/></g>`;
}

function svg(width: number, height: number, body: string) {
  return `<svg xmlns="http://www.w3.org/2000/svg" width="${width * 2}" height="${height * 2}" viewBox="0 0 ${width} ${height}">${body}</svg>`;
}

type Art = { svg: string; width: number; height: number; anchor: "center" | "bottom" };

const KIND_ART: Record<MarkerKind, () => Art> = {
  favorite: () => ({
    width: 32,
    height: 32,
    anchor: "center",
    svg: svg(
      32,
      32,
      `<circle cx="16" cy="16" r="14" fill="${C.surface}" stroke="${C.highlight}" stroke-width="2"/>${glyph("heart", 7, 7.5, 18, C.highlight, true)}`,
    ),
  }),
  wantToGo: () => ({
    width: 32,
    height: 32,
    anchor: "center",
    svg: svg(
      32,
      32,
      `<circle cx="16" cy="16" r="14" fill="${C.surface}" stroke="${C.highlight}" stroke-width="2"/>${glyph("bookmark", 7, 7, 18, C.highlight, true)}`,
    ),
  }),
  jointVisited: () => ({
    width: 36,
    height: 44,
    anchor: "bottom",
    svg: svg(
      36,
      44,
      `<path d="${PIN}" fill="${C.brand}" stroke="${C.background}" stroke-width="1.5"/>${glyph("heart", 10, 9.5, 16, C.foreground, true)}`,
    ),
  }),
  planned: () => ({
    width: 36,
    height: 44,
    anchor: "bottom",
    svg: svg(
      36,
      44,
      `<path d="${PIN}" fill="${C.surface}" stroke="${C.brand}" stroke-width="2.5"/>${glyph("calendar", 10, 9, 16, C.brand)}`,
    ),
  }),
  soloVisited: () => ({
    width: 36,
    height: 44,
    anchor: "bottom",
    svg: svg(
      36,
      44,
      `<path d="${PIN}" fill="${C.surface}" stroke="${C.foreground}" stroke-width="2" stroke-dasharray="4 3"/>${glyph("check", 9, 8, 18, C.foreground)}`,
    ),
  }),
  plain: () => poiArt("OTHER"),
};

function poiArt(category: PlaceCategory): Art {
  return {
    width: 24,
    height: 24,
    anchor: "center",
    svg: svg(
      24,
      24,
      `<circle cx="12" cy="12" r="10" fill="${C.raised}" stroke="${C.muted}" stroke-width="1"/>${glyph(categoryIcon(category), 6, 6, 12, C.glyph)}`,
    ),
  };
}

function badgeArt(badge: "partner" | "both"): Art {
  const fill = badge === "both" ? C.brand : C.raised;
  const stroke = badge === "both" ? C.background : C.foreground;
  return {
    width: 20,
    height: 20,
    anchor: "center",
    svg: svg(20, 20, `<circle cx="10" cy="10" r="8.5" fill="${fill}" stroke="${stroke}" stroke-width="1.5"/>`),
  };
}

const CATEGORIES: PlaceCategory[] = [
  "RESTAURANT",
  "BAR",
  "CAFE",
  "CLUB",
  "PARK",
  "THEATER",
  "CINEMA",
  "MUSEUM",
  "OTHER",
];

/** Every image the marker layers use, by MapLibre image id. */
export function markerImages(): Record<string, Art> {
  const images: Record<string, Art> = {};
  for (const kind of Object.keys(KIND_ART) as MarkerKind[]) {
    if (kind !== "plain") images[`marker-${kind}`] = KIND_ART[kind]();
  }
  for (const category of CATEGORIES) images[`poi-${category}`] = poiArt(category);
  images["badge-partner"] = badgeArt("partner");
  images["badge-both"] = badgeArt("both");
  return images;
}

export function svgDataUrl(markup: string) {
  return `data:image/svg+xml;charset=utf-8,${encodeURIComponent(markup)}`;
}

/** The marker artwork for a kind as a data URL (for the legend). */
export function markerArtUrl(kind: MarkerKind, category: PlaceCategory = "OTHER"): string {
  return svgDataUrl(kind === "plain" ? poiArt(category).svg : KIND_ART[kind]().svg);
}

export function badgeArtUrl(badge: "partner" | "both"): string {
  return svgDataUrl(badgeArt(badge).svg);
}

/** Loads every marker image into the map (at 2x for sharp edges). */
export async function addMarkerImages(map: MapLibreMap) {
  await Promise.all(
    Object.entries(markerImages()).map(async ([id, art]) => {
      const image = new Image(art.width * 2, art.height * 2);
      image.src = svgDataUrl(art.svg);
      await image.decode();
      if (!map.hasImage(id)) map.addImage(id, image, { pixelRatio: 2 });
    }),
  );
}
