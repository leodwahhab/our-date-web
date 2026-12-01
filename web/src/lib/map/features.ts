import type { MapMarker, PlaceCategory, PlacePartner, ProviderPlace } from "@/lib/places";
import { providerKey } from "@/lib/places";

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
  /** Partner initials for the badge ("B"). */
  badgeText?: string;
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

export function badgeFor(marker: Pick<MapMarker, "mine" | "partner">): MarkerBadge {
  const partner = marker.partner.favorite || marker.partner.wantToGo;
  if (!partner) return null;
  return marker.mine.favorite || marker.mine.wantToGo ? "both" : "partner";
}

export function partnerInitials(partner: PlacePartner | null | undefined): string | undefined {
  const words = partner?.displayName.trim().split(/\s+/).filter(Boolean) ?? [];
  if (words.length === 0) return undefined;
  const first = Array.from(words[0])[0] ?? "";
  const last = words.length > 1 ? (Array.from(words[words.length - 1])[0] ?? "") : "";
  return (first + last).toLocaleUpperCase();
}

export { providerKey };

export type MapFeatureSources = {
  /** My and my partner's flagged places (`useMarkers`). */
  marked: MapMarker[];
  partner?: PlacePartner | null;
  /** POIs of the active category chip. */
  pois: ProviderPlace[];
};

/** Merges every source into one feature per place. Flagged places win over plain POIs. */
export function buildMapFeatures({ marked, partner, pois }: MapFeatureSources): MapFeature[] {
  const byKey = new Map<string, MapFeature>();
  const initials = partnerInitials(partner);
  for (const m of marked) {
    const key = providerKey(m.place);
    const favorite = m.mine.favorite || m.partner.favorite;
    const badge = badgeFor(m);
    byKey.set(key, {
      key,
      placeId: m.place.id,
      provider: m.place.provider,
      providerId: m.place.providerId,
      name: m.place.name,
      lat: m.place.lat,
      lon: m.place.lon,
      category: m.place.category,
      address: m.place.address,
      kind: favorite ? "favorite" : "wantToGo",
      badge,
      badgeText: badge ? initials : undefined,
    });
  }
  for (const p of pois) {
    const key = providerKey(p);
    if (byKey.has(key)) continue;
    byKey.set(key, { key, ...p, kind: "plain", badge: null });
  }
  return [...byKey.values()];
}
