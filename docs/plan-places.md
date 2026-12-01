# Plan: Map and places

## Decisions
- **Provider stack** (free, no card): MapLibre GL with OSM-based free-tier tiles, Photon for search and autocomplete, an Overpass-style source for POIs, OpenRouteService or OSRM for routes. Everything sits behind provider interfaces in the API (search, place details, POIs, route), so Google can be swapped in later. POI responses are cached.
- **Place identity**: our own `place` table, created lazily the first time any user interacts with a provider place. It stores the provider ID and a snapshot (name, lat/lon, category, address). All user data links to `place.id`.
- **Discovery**: category chips (restaurants, bars, clubs, parks, theaters, cafes, ...) fetch POIs for the visible area. Search box with autocomplete. Tapping a POI opens a detail sheet with Favorite, Want to go, I've been here, and Add to a date.
- **Markers**: favorite and want-to-go are two independent per-user toggles. Partner initials or color badge shows who set them.

| Thing | Who sees it | Marker |
|---|---|---|
| Joint visited | Both | Filled pin with a heart |
| Planned date stop | Both | Pin with calendar/clock |
| Favorite | Owner and partner | Heart icon |
| Want to go | Owner and partner | Bookmark icon |
| Solo visited | Owner only | Visited pin, dashed outline |
| Plain POI | Everyone | Small category icon |

  Precedence when several apply: planned > joint visited > favorite/want-to-go > solo visited > plain.
- **Map UX**: clustering on zoom-out, a legend, and layer toggles per marker type. Default center is the user's geolocation, falling back to a configurable default city.

## Build order
1. Provider interfaces and implementations, POI caching.
2. `place` table, lazy creation, `favorite` / `want_to_go` flags.
3. Map UI: tiles, chips, search, detail sheet.
4. Marker rendering, legend, toggles, clustering.

## Verification
- POIs load for the viewport and are cached. Search returns results.
- Starring a place shows the marker for the owner and the partner (not for others).
- Swapping a provider implementation needs no change outside its interface.

## Deferred (v2)
Google Maps provider, photos, ratings aggregates, custom tags and lists.
