import type { MapMarker, PlaceCategory, PlacePartner, ProviderPlace } from "@/lib/places";
import { providerKey } from "@/lib/places";
import { markerBadge, markerKind, markerRank, type MarkerInputs } from "./precedence";

/** Who set a favorite / want-to-go: drawn as a small badge on the marker. */
export type MarkerBadge = "partner" | "both" | null;

/** What a marker shows. See `markerKind` in `@/lib/map/precedence`. */
export type MarkerKind =
  | "planned"
  | "jointVisited"
  | "favorite"
  | "wantToGo"
  | "soloVisited"
  | "plain";

/** A place as any marker source knows it. `id` is our place id, when it exists. */
export type MarkerPlace = ProviderPlace & { id?: string };

/**
 * A marker input from a feature other than places (visits, dates). Each one marks a place as
 * planned and/or visited; several inputs for the same place are combined.
 */
export type PlaceMarkerInput = {
  place: MarkerPlace;
  planned?: boolean;
  jointVisited?: boolean;
  soloVisited?: boolean;
};

/** One point on the map, after merging every source for the same place. */
export type MapFeature = {
  /** `provider:providerId`: the same place from any source has the same key. */
  key: string;
  /** Our place id, when the place exists in our database. */
  placeId?: string;
  provider: string;
  providerId: string;
  name: string;
  lat: number;
  lon: number;
  category: PlaceCategory;
  address?: string;
  kind: MarkerKind;
  badge: MarkerBadge;
  /** Partner initials for the badge ("BS"). */
  badgeText?: string;
  /** Lower draws on top (see `markerRank`). */
  rank: number;
};

export type MapFeatureSources = {
  /** My and my partner's flagged places (`useMarkers`). */
  marked: MapMarker[];
  partner?: PlacePartner | null;
  /** POIs of the active category chip. */
  pois: ProviderPlace[];
  /** Visited and planned places from the visits and dates features. */
  extras?: PlaceMarkerInput[];
  /** Marker kinds switched on in the layer toggles (default: all). */
  visible?: ReadonlySet<MarkerKind>;
};

/** The provider-place view of a feature (to upsert it or show it in the sheet). */
export function featureToProviderPlace(f: MapFeature): ProviderPlace {
  return {
    provider: f.provider,
    providerId: f.providerId,
    name: f.name,
    lat: f.lat,
    lon: f.lon,
    category: f.category,
    address: f.address,
  };
}

export function partnerInitials(partner: PlacePartner | null | undefined): string | undefined {
  const words = partner?.displayName.trim().split(/\s+/).filter(Boolean) ?? [];
  if (words.length === 0) return undefined;
  const first = Array.from(words[0])[0] ?? "";
  const last = words.length > 1 ? (Array.from(words[words.length - 1])[0] ?? "") : "";
  return (first + last).toLocaleUpperCase();
}

/**
 * Merges every source into one feature per place (by provider ref) and picks its marker with
 * the precedence rules. Places whose every applicable kind is toggled off are left out.
 */
export function buildMapFeatures({
  marked,
  partner,
  pois,
  extras = [],
  visible,
}: MapFeatureSources): MapFeature[] {
  const places = new Map<string, { place: MarkerPlace; inputs: MarkerInputs }>();
  const entry = (place: MarkerPlace) => {
    const key = providerKey(place);
    let found = places.get(key);
    if (!found) {
      found = { place, inputs: {} };
      places.set(key, found);
    } else if (!found.place.id && place.id) {
      found.place = place;
    }
    return found;
  };

  for (const m of marked) {
    const e = entry(m.place);
    e.inputs.mine = m.mine;
    e.inputs.partner = m.partner;
  }
  for (const x of extras) {
    const e = entry(x.place);
    e.inputs.planned ||= !!x.planned;
    e.inputs.jointVisited ||= !!x.jointVisited;
    e.inputs.soloVisited ||= !!x.soloVisited;
  }
  for (const p of pois) entry(p);

  const initials = partnerInitials(partner);
  const features: MapFeature[] = [];
  for (const [key, { place, inputs }] of places) {
    const kind = markerKind(inputs, visible);
    if (!kind) continue;
    const badge = markerBadge(kind, inputs);
    features.push({
      key,
      placeId: place.id,
      provider: place.provider,
      providerId: place.providerId,
      name: place.name,
      lat: place.lat,
      lon: place.lon,
      category: place.category,
      address: place.address,
      kind,
      badge,
      badgeText: badge ? initials : undefined,
      rank: markerRank(kind),
    });
  }
  return features;
}

export { providerKey };
