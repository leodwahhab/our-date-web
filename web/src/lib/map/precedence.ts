import type { MarkerBadge, MarkerKind } from "./features";

/** Everything known about one place that affects its marker. All optional. */
export type MarkerInputs = {
  /** A stop of one of our planned dates (plan-dates). */
  planned?: boolean;
  /** We visited it together (plan-visits). */
  jointVisited?: boolean;
  /** I visited it without my partner (plan-visits; only ever my own). */
  soloVisited?: boolean;
  mine?: { favorite: boolean; wantToGo: boolean };
  partner?: { favorite: boolean; wantToGo: boolean };
};

/**
 * Marker kinds from most to least important (plan-places): planned > joint visited >
 * favorite / want-to-go > solo visited > plain. Within the favorite / want-to-go tier a favorite
 * (heart) wins over want-to-go (bookmark).
 */
export const MARKER_PRECEDENCE: readonly MarkerKind[] = [
  "planned",
  "jointVisited",
  "favorite",
  "wantToGo",
  "soloVisited",
  "plain",
];

/** Lower is more important (used to draw important markers on top). */
export function markerRank(kind: MarkerKind): number {
  return MARKER_PRECEDENCE.indexOf(kind);
}

function applies(kind: MarkerKind, i: MarkerInputs): boolean {
  switch (kind) {
    case "planned":
      return !!i.planned;
    case "jointVisited":
      return !!i.jointVisited;
    case "favorite":
      return !!(i.mine?.favorite || i.partner?.favorite);
    case "wantToGo":
      return !!(i.mine?.wantToGo || i.partner?.wantToGo);
    case "soloVisited":
      return !!i.soloVisited;
    case "plain":
      return true;
  }
}

/**
 * The marker to draw for a place: the most important kind that applies and is visible (layer
 * toggles). `null` when every applicable kind is hidden.
 */
export function markerKind(
  inputs: MarkerInputs,
  visible: ReadonlySet<MarkerKind> = new Set(MARKER_PRECEDENCE),
): MarkerKind | null {
  return MARKER_PRECEDENCE.find((kind) => visible.has(kind) && applies(kind, inputs)) ?? null;
}

/**
 * Who set the favorite / want-to-go shown by a marker of `kind`: `partner` (only them), `both`,
 * or `null` (only me, or the marker isn't a favorite / want-to-go).
 */
export function markerBadge(kind: MarkerKind | null, inputs: MarkerInputs): MarkerBadge {
  if (kind !== "favorite" && kind !== "wantToGo") return null;
  const flag = kind === "favorite" ? "favorite" : "wantToGo";
  const partner = !!inputs.partner?.[flag];
  if (!partner) return null;
  return inputs.mine?.[flag] ? "both" : "partner";
}
