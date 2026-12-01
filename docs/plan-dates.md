# Plan: Dates and routes

## Decisions
- **Date**: owned by the couple. Fields: title, datetime, status (`planned`, `done`, `cancelled`), notes, travel mode, and an ordered list of 1 or more stops (place refs). A route is simply the ordered stops of a Date.
- **Editing**: either partner can create or edit. Last-write-wins, no approval flow. Stops are reordered by dragging.
- **Routing**: the route between stops is drawn via the routing provider. The travel mode is walk, drive, or transit if the provider supports it. There is an "Open in Google Maps" link for turn-by-turn directions. No stop-order optimization.
- **Completion**: after the datetime passes, the Date shows "Did this happen?". Either partner can confirm (status becomes `done` and a Visit is created for both partners at each stop) or cancel (status becomes `cancelled`, no Visits). Nothing is auto-confirmed.
- **Sync**: the partner sees changes on refetch or window focus.
- **On leaving a couple**: each person keeps a personal copy of their dates. Partner-authored notes are removed.
- **No notifications or reminders** in the MVP.

## Build order
1. `date` and `date_stop` tables and endpoints.
2. Date editor UI: stops, reorder, datetime, travel mode.
3. Route rendering and the Google Maps link.
4. The confirm and cancel flow, including Visit creation.

## Verification (API integration tests + Playwright smoke)
- Confirming creates one Visit per partner per stop. Cancelling creates none.
- Both partners can edit. The planned stops show on both maps.
- Leaving a couple keeps each person's copy.

## Deferred (v2)
Reminders and email notifications, stop-order optimization, real-time sync, calendar export.

## Implementation notes (for later plans)

**Decisions made while building**
- **Table names**: `date_plan` (not `date`: DATE is an SQL keyword and a type name), `date_stop`,
  `date_note` (V5). `visit.date_id` now references `date_plan(id) ON DELETE SET NULL`.
- **Ownership**: exactly one of `couple_id` (a shared date, `ON DELETE CASCADE` with the couple) or
  `owner_user_id` (a personal date) is set (CHECK). Someone in a couple (even before the partner
  joins) creates shared dates; **a solo user creates personal dates**, so the app works solo. A
  personal date stays private after its owner joins a couple (it is never shared retroactively).
  Visibility is computed at read time: owner, or a current member of `couple_id`. Anyone else gets
  404 `date_not_found` (no leak that it exists).
- **Notes are per author**: one `date_note` row per (date, author). Both partners read each other's
  notes on a shared date; each edits only their own (the `note` field of `DateFields` is the
  caller's own note; blank removes it). This is what makes "partner-authored notes are removed" on
  leave a plain filter.
- **Editing**: either partner, last write wins (`updated_by` / `updated_at` record who). Saving
  replaces title, time, travel mode and the ordered stops (1 to 25; a place may repeat). Done and
  cancelled dates are read-only (409 `date_closed`) but can be deleted. Deleting a date keeps the
  visits it created (their `date_id` becomes NULL).
- **Confirm / cancel**: `POST /api/dates/{id}/confirm` locks the date row (`FOR UPDATE`), refuses
  before `starts_at` (409 `date_not_started`) and on cancelled dates (409 `date_cancelled`), sets
  `DONE`, and creates the visits in the same transaction: `VisitService.createJointVisits` on a
  shared date (both partners, joint), the new `VisitService.createOwnVisits` on a personal date
  (only the owner, never joint, even if they have a new partner now). Idempotent: confirming again
  creates nothing. The client sends `visitedOn` = the date's local day (validated within one day of
  the UTC day; absent: the UTC day). Cancel sets `CANCELLED` and creates nothing (409
  `date_already_done` on done dates). Nothing is ever confirmed automatically;
  `awaitingConfirmation` (planned and past) drives the "Did this happen?" prompt.
- **Leaving** (`DateLeaveListener`, `CoupleLeaveListener` `@Order(100)`): every shared date is copied
  into a personal date for each member (not the leaving user when the reason is
  `ACCOUNT_DELETED`) with the same plan, status and stops and only that member's own note. That
  member's visits pointing at the original are re-pointed to their copy. The originals cascade away
  with the couple.
- **Export**: section `dates` (`@Order(120)`): personal and shared dates with stops and only the
  user's own note (`myNote`).
- **Travel modes**: any `TravelMode` is stored; the editor offers `GET /api/routes/modes` (WALK and
  DRIVE today) and keeps a saved mode selectable. An unsupported mode only means no route is drawn.
- **Google Maps link**: `googleMapsDirectionsUrl(stops, mode)` (`@/lib/map/google-maps`): one stop
  is directions from wherever the person is; otherwise first stop = origin, last = destination,
  the rest waypoints (Google takes at most 9, extra ones are dropped).

**API (`com.ourdate.api.dates`)**
| Operation | Endpoint | Errors (`code`) |
|---|---|---|
| `createDate` | `POST /api/dates` `DateFields {title, startsAt, travelMode, stopPlaceIds, note?}` -> 201 | 400, 404 `place_not_found` |
| `listDates` | `GET /api/dates?when=UPCOMING\|PAST` (absent: all, soonest first) | |
| `getDate` | `GET /api/dates/{id}` | 404 `date_not_found` |
| `updateDate` | `PUT /api/dates/{id}` `DateFields` (full replace, my note) | 400, 404, 409 `date_closed` |
| `deleteDate` | `DELETE /api/dates/{id}` -> 204 | 404 |
| `setDateStops` | `PUT /api/dates/{id}/stops` `{placeIds}` | 400, 404, 409 `date_closed` |
| `addDateStop` | `POST /api/dates/{id}/stops` `{placeId}` (append) | 404, 409 `date_closed` / `too_many_stops` |
| `confirmDate` | `POST /api/dates/{id}/confirm` `{visitedOn?}` | 400 `invalid_visit_date`, 404, 409 `date_not_started` / `date_cancelled` |
| `cancelDate` | `POST /api/dates/{id}/cancel` | 404, 409 `date_already_done` |

`DateResponse`: `id, title, startsAt, status (PLANNED/DONE/CANCELLED), travelMode, shared,
awaitingConfirmation, stops [{position, place: PlaceResponse}], notes [{author, mine, body,
updatedAt}], createdBy?, updatedBy?, createdAt, updatedAt`.

**Web**
- `@/lib/dates`: `useDates` (`["dates", "all"]`), `useDate` (`["dates", "detail", id]`),
  `useCreateDate`, `useUpdateDate`, `useDeleteDate`, `useAddDateStop`, `useConfirmDate`,
  `useCancelDate` (each invalidates `["dates"]`, `["visits"]` and `["markers"]`),
  `dateErrorMessage`, `splitDates` (to confirm / coming up / past), `plannedDates`,
  `plannedMarkerInputs` (appended to `extras` in `MapHome`), `moveItem`, local-time helpers.
- Pages: `/dates` (list, "Did this happen?" prompts), `/dates/new` and `/dates/[id]`
  (`DateScreen`: map with the stops as planned markers and the route, `SearchPill` to add stops,
  the editor in the `BottomSheet`). A "Dates" link sits in the header nav until the tab bar lands.
- Components (`@/components/dates`): `DateEditor`, `StopList` (drag the handle, arrow keys on the
  handle, or Move up / Move down; moves are announced), `RouteSummary` (time, distance, "Open in
  Google Maps"), `ConfirmPrompt`, `DateCard`, `AddToDatePanel` (the place sheet's "Add to a date":
  add to a planned date, or start a new one with this place and open it).
- Next.js keeps visited pages alive (hidden) with cache components, so `/dates/new` resets its
  draft after saving; tests should query by role (hidden copies are skipped).
- **Playwright smoke test** (`web/e2e/smoke.spec.ts`, `npm run test:e2e`): magic-link sign-in,
  create our couple, plan a date. Our API and Supabase's browser calls are mocked with
  `page.route`; `e2e/fake-supabase.mjs` answers the server-side auth calls (code exchange and the
  proxy's session check) and serves a blank map style. Ports 3157 / 3158 / 3159, servers never
  reused. CI: the separate `e2e` job in `web.yml`.
