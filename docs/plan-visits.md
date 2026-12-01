# Plan: Visits

## Decisions
- **Visit**: the core "been there" record. Fields: user, place, optional date (past dates allowed, e.g. "March 2024"), with-partner flag, rating 1-5 (per person), and a couple-private note.
- **Ways to create one**:
  - Quick "I've been here" on any place, with an optional past date.
  - A confirmed Date creates a Visit for both partners at each stop (see `plan-dates.md`).
- **Visibility**:
  - Joint visits are visible to both partners.
  - Solo visits are visible only to their owner, drawn with a dashed outline.
  - The note is visible to the partner. There are no photos in the MVP.
- **On leaving a couple**: each person keeps their own Visits, ratings and notes. The partner's data is removed from view.

## Build order
1. `visit` table and endpoints (create, edit, delete, list).
2. Quick-log UI from the place detail sheet.
3. Visibility rules (joint vs solo) and rating and note fields.

## Verification (API integration tests)
- A solo visit never appears in the partner's responses.
- A joint visit appears for both. Leaving keeps each person's own copy.

## Deferred (v2)
Photos, public notes and public ratings, aggregate ratings.

## Implementation notes (for later plans)

**Decisions made while building**
- **Partial dates**: `visitedOn` is optional. The API speaks an ISO prefix: `2024` (year), `2024-03`
  (month, "March 2024") or `2024-03-15` (day). The table stores `visited_on` (the first day of the
  period) plus `visited_on_precision` (`DAY` / `MONTH` / `YEAR`), so visits sort by date. `VisitedOn`
  (`com.ourdate.api.visits`) parses and prints it. Dates that don't exist answer 400
  `invalid_visit_date`; dates in the future answer 400 `visit_date_in_future` (one day of slack over
  UTC for time zones ahead of it).
- **"Joint", precisely**: a visit is visible to someone other than its owner iff `with_partner = true`
  AND `visit.couple_id` is the couple that owner and viewer are both in right now. `couple_id` is the
  owner's couple when they switched "with my partner" on (no foreign key: couples are deleted when they
  dissolve and the stale id then matches nobody). So:
  - leaving hides the ex-partner's joint visits from both people with no row changing (each keeps their
    own, still marked `withPartner`, but `joint` is now false and they draw as solo);
  - a later partner never sees visits made with someone else (a new couple has a new id), even if the
    old visit is edited (editing keeps its `couple_id` unless "with my partner" is switched off and on
    again);
  - "with my partner" needs a partner now: 409 `partner_required` when solo or before anyone joined.
  The note and rating travel with the visit, so the partner sees them on joint visits only.
- **Ownership**: each partner has their own row for a visit made together (own rating and note). Only the
  owner can edit or delete: the partner gets 403 `not_visit_owner`; anyone who can't see the visit gets
  404 `visit_not_found` (no leak that it exists).
- **Leaving**: nothing to do. Visits are user-owned and visibility is computed from `couple_member` at
  read time, so there is no `CoupleLeaveListener` for visits (covered by `VisitsIntegrationTest`).
  Account deletion cascades the user's visits (`user_id ... ON DELETE CASCADE`); the partner's own rows stay.
- Rating 1 to 5 or none (bean validation and a `CHECK`), note up to 2000 characters (both).

**API (`com.ourdate.api.visits`)**
| Operation | Endpoint | Errors (`code`) |
|---|---|---|
| `createVisit` | `POST /api/visits` `{placeId, visitedOn?, withPartner, rating?, note?}` -> 201 | 400 `invalid_visit_date` / `visit_date_in_future` / bad field, 404 `place_not_found`, 409 `partner_required` |
| `listVisits` | `GET /api/visits?placeId` (mine + my partner's joint, newest first) | |
| `updateVisit` | `PUT /api/visits/{id}` (full replace: omitted optional fields are cleared) | 400, 403 `not_visit_owner`, 404 `visit_not_found`, 409 `partner_required` |
| `deleteVisit` | `DELETE /api/visits/{id}` -> 204 | 403 `not_visit_owner`, 404 `visit_not_found` |

`VisitResponse` has `place` (the shared `PlaceResponse`), `visitedOn`, `withPartner`, `joint` (computed for
the caller), `mine`, `owner {id, displayName, avatarUrl}`, `rating`, `note`, timestamps.

**For the dates plan**
- **Creating visits on confirm**: inject `VisitService` and call, inside the confirm transaction (after
  locking the date row and setting it `done`):
  ```java
  List<UUID> createJointVisits(UUID confirmingUserId, UUID dateId, Collection<UUID> placeIds, LocalDate visitedOn)
  ```
  It is `@Transactional` (REQUIRED), so it joins the caller's transaction and rolls back with it. With a
  partner, it creates a joint visit (`withPartner`, current `couple_id`) for both people at each distinct
  place; solo (e.g. a personal copy after leaving), only the caller's own non-joint visits. Visits get
  `visitedOn` = that day with DAY precision (`null` for none), no rating or note. Idempotent per
  `(date_id, user_id, place_id)` (partial unique index, `ON CONFLICT DO NOTHING`): confirming twice
  creates nothing new. Returns the ids it created. Places must exist (`place(id)` foreign key). Cancel
  creates nothing, so don't call it.
- **Link to the date**: `visit.date_id uuid` exists with no foreign key (the `date` table didn't exist yet).
  Add it in your migration, and use `ON DELETE SET NULL`, never CASCADE: the leave flow deletes the couple's
  dates (after copying them), and visits must survive that:
  ```sql
  ALTER TABLE visit ADD CONSTRAINT visit_date_id_fkey FOREIGN KEY (date_id) REFERENCES date (id) ON DELETE SET NULL;
  ```
  If you want a personal date copy to keep pointing at its visits, re-point `visit.date_id` to the copy
  in your `CoupleLeaveListener` (the owner's visits only). `date_id` is not in `VisitResponse` yet; add
  it there if the UI needs "from our date on ...".
- **Markers**: the web builds `extras` in `MapHome` (`src/app/(app)/map-home.tsx`):
  `const extras = useMemo(() => visitMarkerInputs(visits.data ?? []), [visits.data])`.
  Append the planned stops (`{ place, planned: true }` per stop place, from your dates query) to that
  array; `buildMapFeatures` merges inputs for the same place and the precedence picks
  planned > joint visited > favorite > want to go > solo visited. `visitMarkerInputs` (`@/lib/visits`)
  marks `jointVisited` when any visible visit there is joint and `soloVisited` only for my own non-joint
  ones. `MapHome.open()` also resolves our place id from `extras`.
- After confirming a date, invalidate `["visits"]` (and `["markers"]`) so visited markers and the place
  sheet history refresh; the hooks below already do this for their own mutations.

**Web**
- `@/lib/visits`: `useVisits()` (everything I can see, key `["visits", "all"]`), `usePlaceVisits(placeId)`
  (`["visits", "place", id]`), `useCreateVisit`, `useUpdateVisit`, `useDeleteVisit` (each invalidates
  `["visits"]` and `["markers"]`), `visitErrorMessage`, `formatVisitedOn` ("March 2024"),
  `visitMarkerInputs`.
- `@/components/visits`: `VisitForm` ("Log a visit" / edit; precision chips No date / A day / A month /
  A year, the "With <partner>" switch only when there is a partner, `RatingInput`, note with a hint
  saying who can read it), `VisitHistory`, `PlaceVisits` (form + history for the place sheet),
  `RatingInput` / `RatingStars` (native radio group; filled stars plus "4 of 5" text).
- `BeenHereAction` now takes `open`, `formId`, `onToggle` (it controls the form, `aria-expanded`), and
  `ActionButton` accepts `expanded` / `controls` for buttons that open a panel. The place is created
  (`ensurePlaceId()`) only when the visit is saved.
- Default for "With <partner>" is off (plan-ux flow 3 ends on a solo visited marker).
