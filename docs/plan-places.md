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
Google Maps tiles (Google Places data is optional, see deploy.md), photos, ratings aggregates, custom tags and lists.

## Implementation notes (for later plans)

**Decisions made while building**
- **Providers** (`com.ourdate.api.places.provider`): `PlaceSearchProvider` (Photon), `PoiProvider` (chains built in `ProviderChainConfig` as `PoiSources`: the OSM map gets Geoapify when `GEOAPIFY_API_KEY` is set, then Overpass; the Google map (`basemap=GOOGLE`, web built with `NEXT_PUBLIC_GOOGLE_MAPS_API_KEY`) gets Google Places first when `GOOGLE_PLACES_API_KEY` is set, uncached) and
  `PlaceDetailsProvider` (Overpass for `osm` refs, Google for `google` refs), `RouteProvider` (OSRM). Only our own
  types cross the seam (`ProviderPlace`, `PlaceRef`, `PlaceCategory`, `TravelMode`, `Route`, `LatLon`,
  `BoundingBox`); wire formats stay in `provider.osm`. The OSM beans are declared in
  `OsmProvidersConfig`: to swap in Google, replace that one class. URLs and a generic User-Agent
  are in `ourdate.places.osm.*` (`PHOTON_URL`, `OVERPASS_URL`, `OVERPASS_MIRRORS`, `OSRM_WALK_URL`, `OSRM_DRIVE_URL`,
  `PLACES_USER_AGENT`). Bean creation makes no network call.
- **Place identity**: provider `osm`, provider id `N123` / `W123` / `R123` (OSM node/way/relation), the
  same for search and POI results.
- **POI cache**: Caffeine (`PlacesCacheConfig`), per category and 0.02° tile, TTL
  `PLACES_POI_CACHE_TTL` (24h; a failed tile is remembered for 1 min so a flaky Overpass isn't hammered). Missing tiles are fetched with one Overpass query over their
  bounding box. More than 25 tiles answers 422 `area_too_large` (the web shows "Zoom in"). Failures
  are not cached. Provider details are cached the same way.
- **Lazy creation** (`POST /api/places`): the snapshot comes from the provider's details lookup when
  it answers (`snapshot_verified = true`), so a client can't rename a shared place. If the provider is
  down, the client's copy is stored unverified and re-checked on the next upsert.
- **Flags**: one `user_place` row per user and place with two independent booleans (`favorite`,
  `want_to_go`) and their timestamps; the row is deleted when both are off. The partner's flags are
  resolved at read time from `couple_member`, so flags set before pairing are visible and leaving
  hides them. Nothing to do on leave; account deletion cascades. `place` rows stay (no personal data).
- **Routes**: OSRM instances serve one profile each, so walk and drive use the FOSSGIS servers
  (`routing.openstreetmap.de/routed-foot` and `/routed-car`; the public `router.project-osrm.org` demo is
  car only). There is no transit: `GET /api/routes/modes` returns `["WALK", "DRIVE"]`. Blank URL
  disables a mode.
- **Basemap**: OpenFreeMap "dark" (`NEXT_PUBLIC_MAP_STYLE_URL`), free with no key; MapLibre shows its
  attribution. Default centre `NEXT_PUBLIC_DEFAULT_CENTER` (`lat,lon`, default São Paulo). The browser's
  location only centres the map; the API only ever gets the visible bbox (POIs) and map centre (search
  ranking).
- **MapLibre worker**: `scripts/copy-maplibre-worker.mjs` copies it to `public/` before `dev` and `build`
  (gitignored), and `src/proxy.ts` skips `.mjs` so it isn't redirected to login.
- **Not from the prototype**: the Claude Design prototype wasn't available while building, so the map
  UI follows plan-ux sections 3 to 5 with the existing tokens. The bottom tab bar is not built yet.
  Map markers on the canvas aren't keyboard-focusable; keyboard users reach places through search.

**API (`com.ourdate.api.places`)**
| Operation | Endpoint | Errors (`code`) |
|---|---|---|
| `searchPlaces` | `GET /api/places/search?q&lat&lon` | 503 `places_unavailable` |
| `listPois` | `GET /api/places/pois?south&west&north&east&category` | 400 `invalid_area` / `unsupported_category`, 422 `area_too_large`, 503 `places_unavailable` |
| `upsertPlace` | `POST /api/places` (a search/POI result) -> `PlaceResponse` with `id` | 400 |
| `getPlace` | `GET /api/places/{id}` (my flags, partner's flags) | 404 `place_not_found` |
| `setMyPlaceFlags` | `PUT /api/places/{id}/flags` `{favorite?, wantToGo?}` | 404 `place_not_found` |
| `listMyMarkers` | `GET /api/markers` (my and my partner's flagged places) | |
| `listRouteModes` | `GET /api/routes/modes` | |
| `getRoute` | `POST /api/routes` `{points: [{lat, lon}] (2-25), mode}` -> distance, duration, `path` | 422 `route_mode_unsupported` / `route_not_found`, 503 `places_unavailable` |

- Server side, inject `PlaceService` for `upsert(ProviderPlace)` or `RouteProvider` directly
  (`supportedModes()`, `route(points, mode)`). Visits and date stops reference `place(id)` (`ON DELETE
  CASCADE` is fine: places are never deleted today).
- Export: section `places` (`@Order(100)`). Taken: profile 0, couple 10, places 100.

**Web**
- Hooks in `@/lib/places`: `usePlaceSearch`, `usePois`, `usePlace`, `useMarkers`, `useUpsertPlace`,
  `useSetPlaceFlags`, `useRouteModes`, `useRoute(points, mode)`; `placeErrorMessage`, `providerKey`,
  `CATEGORIES`. Keys start with `["places", ...]`, `["markers"]` and `["routes", ...]`, so join/leave
  refetches them.
- **Getting a place id from the sheet**: every sheet action receives `PlaceActionContext`
  (`@/components/map/place-actions`): `{ place, placeId, ensurePlaceId }`. `ensurePlaceId()` returns our
  id, creating the place first if needed; call it in the action's handler, not on render.
- **"I've been here" / "Add to a date"**: replace the bodies of `BeenHereAction` and `AddToDateAction` in
  `place-actions.tsx` (both are disabled placeholders with `TODO(plan-visits)` / `TODO(plan-dates)`).
  Use `ActionButton` for the same look. After creating a visit or stop, invalidate the query that feeds
  the markers (below).
- **Markers**: `buildMapFeatures({ marked, partner, pois, extras, visible })` (`@/lib/map/features`)
  merges sources by provider ref and picks each marker with `markerKind(inputs, visible)`
  (`@/lib/map/precedence`: planned > joint visited > favorite > want to go > solo visited > plain;
  hidden kinds fall through). To show visited / planned places, build
  `PlaceMarkerInput[]` (`{ place: { id, provider, providerId, name, lat, lon, category, address },
  planned?, jointVisited?, soloVisited? }`) from the visits / dates queries and pass it as `extras` in
  `MapHome` (replace `NO_EXTRAS` in `src/app/(app)/map-home.tsx`). Solo visits must only ever be the
  user's own. The legend and toggles already cover every kind, and the artwork is in `marker-images.ts`.
- **Map component** (`@/components/map/map-view`, default export, client-only: load it with
  `next/dynamic` and `ssr: false`): props `initialCenter`, `features`, `selectedKey`, `route` (a
  `LatLon[]` drawn as the yellow dashed line, e.g. `useRoute(stops, mode).data?.path`), `onSelect`,
  `onBackgroundClick`, `onViewportChange`. Its ref (`MapViewHandle`) has `flyTo(point, zoom?)`,
  `jumpTo(point, zoom?)` and `fitPoints(points)` (fit a date's stops). Tests mock `maplibre-gl` (see
  `map-view.test.tsx`) or `next/dynamic` (see `map-home.test.tsx`).
- `BottomSheet` (`@/components/map/bottom-sheet`) is generic (label, snap, onSnapChange, onClose,
  children): reuse it for the date editor and lists.
