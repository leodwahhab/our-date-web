# Plan: Couples

## Decisions
- **Membership**: a couple has at most 2 members. A user can be in at most one couple, enforced by a DB constraint on active membership.
- **Create and join**: user A creates a couple and gets an invite code or link. User B opens it while logged in and joins, with no approval step. Codes expire after 7 days and can be regenerated.
- **Solo mode**: every user can use the app with no couple. All data is user-owned. A couple only adds shared views and shared Dates.
- **What the partner sees**: your favorites and want-to-go places (including ones created before the couple formed) and joint visits. Never your solo visits.
- **Leaving**: either person can leave, with a confirmation step and a JSON export offered first. Each person keeps their own copy of their dates, visits, stars and notes. The partner's data (their stars, notes, solo visits) is removed from their view. Nothing is inherited by a future partner.
- **Edge cases**:
  - Sole member of a couple whose invite was never accepted leaves: the couple is deleted and the invite is invalidated.
  - Joining with a code while already in another couple fails with "Leave your current couple first".
  - Account deletion leaves the couple first.

## Data model
`couple`, `couple_member` (unique per active user), `invite` (code, expiry, creator).

## Build order
1. Tables and the one-couple-per-user constraint.
2. Create, invite, join endpoints and UI.
3. Leave flow: copy semantics, export, partner-data removal.

## Verification (API integration tests, Testcontainers)
- Second couple for the same user is rejected.
- Expired or reused invites fail. A third member cannot join.
- After leave, each side retains its own data and cannot see the other's.

## Deferred (v2)
Couple name and photo, re-linking to a former partner, sharing past data on request.

## Implementation notes (for later plans)

**Decisions made while building**
- **Leaving dissolves the couple.** When either person leaves, the whole couple ends: both become
  solo, the couple row and its invite are deleted, and the other person has to send a new invite
  to form a new couple. Nobody is left in a half-empty couple that a future partner could join, so
  nothing is inherited. Rows exist only while a couple is active, so "unique per active user" is a
  plain unique index on `couple_member.user_id` (no `left_at` history).
- **Max 2 members**: `CoupleService` locks the couple row (`SELECT ... FOR UPDATE`) before every
  join, leave and invite change. The database backs it up: `couple_member.slot` is 1 (creator) or 2
  (partner) and unique per couple.
- **Invites**: 8 characters without look-alikes (`K7M2QX9P`, shown as `K7M2-QX9P`), case and
  dashes ignored. One live invite per couple, valid 7 days, single use (deleted on join),
  replaced by "Make a new code". The API returns the code; the web builds the link
  (`<origin>/join/<code>`). `/join/[code]` is a signed-in page, so a signed-out visitor goes through
  `/login?next=/join/<code>` and lands back on it.
- **Join has a preview** (`GET /api/invites/{code}`) that runs the same checks as joining, so the
  landing page shows "Leave your current couple first" or "expired" before the Join button. Joining
  itself has no approval step.

**API (`com.ourdate.api.couple`)**
| Operation | Endpoint | Errors (`code`) |
|---|---|---|
| `getMyCouple` | `GET /api/couple` | 404 `not_in_couple` (solo) |
| `createCouple` | `POST /api/couple` | 409 `already_in_couple` |
| `regenerateInvite` | `POST /api/couple/invite` | 404 `not_in_couple`, 409 `couple_full` |
| `previewInvite` | `GET /api/invites/{code}` | same as join |
| `joinCouple` | `POST /api/couple/join` | 404 `invite_not_found`, 410 `invite_expired`, 409 `already_in_couple` / `already_in_this_couple` / `couple_full` |
| `leaveCouple` | `POST /api/couple/leave` | 404 `not_in_couple` |
| `exportMyData` | `GET /api/me/export` | |

**Is X my partner?** Inject `PartnerLookup`: `partnerOf(userId)`, `coupleIdOf(userId)`,
`arePartners(a, b)`. For set-based SQL, self-join `couple_member` (example in its Javadoc). There
are no former partners to filter out: a dissolved couple has no rows. Compute visibility from the
current couple at read time rather than copying data to the partner, so leaving removes the
partner's data from view without touching it.

**Leave hook: `CoupleLeaveListener`**
- `beforeCoupleDissolved(CoupleDissolution d)` runs for every listener bean (`@Order` order) inside
  the leave transaction, after the couple is locked and before it is deleted: the couple, both
  memberships and all rows referencing `couple(id)` still exist. Throwing rolls the leave back.
- `d.coupleId()`, `d.leavingUserId()`, `d.memberIds()` (1 or 2 people, creator first),
  `d.remainingUserId()`, `d.reason()` (`LEFT` or `ACCOUNT_DELETED`).
- Dates (couple-owned, `couple_id ... ON DELETE CASCADE`): copy each date into a personal copy for
  each member (skip the leaving user when the reason is `ACCOUNT_DELETED`), without the other
  person's notes. The originals are deleted by the cascade right after the listeners.
- Visits, stars, notes (user-owned): usually nothing to do, since visibility comes from
  `PartnerLookup`. Remove the partner's rows only where a feature copied them onto yours.
- Account deletion: `CoupleAccountDeletionListener` (`UserDeletionListener`,
  `@Order(Ordered.HIGHEST_PRECEDENCE)`) runs the same flow with reason `ACCOUNT_DELETED` before any
  other deletion listener and before `app_user` is deleted. A solo user is a no-op.

**Export hook: `ExportContributor` (`com.ourdate.api.export`)**
- `GET /api/me/export` returns `{ format: "ourdate-export/1", exportedAt, sections: { ... } }`
  (attachment `ourdate-export-YYYY-MM-DD.json`). Each `ExportContributor` bean adds one section:
  `section()` is the key, `export(userId)` returns records/lists/maps (`null` omits it).
- Taken: `profile` (`@Order(0)`), `couple` (`@Order(10)`). Use `@Order(100)` and up. Export only
  what the user owns or wrote, never the partner's data.

**Errors (all features)**
- Throw `com.ourdate.api.error.ApiException(status, code, detail)`. `ApiExceptionHandler` renders an
  RFC 9457 problem (`application/problem+json`) with a stable snake_case `code`. Keep feature codes
  in one constants class (like `CoupleErrors`).
- Document each error with `@ApiResponse(responseCode = "409", description = "<code>...")` and no
  content; `OpenApiConfig` gives every 4xx/5xx the `ApiProblem` schema.
- Web: `problemCode(error)` from `@/lib/api/errors` reads the code; map it to microcopy in the
  feature module (see `coupleErrorMessage` in `@/lib/couple`).

**Web**
- Hooks in `@/lib/couple`: `useMyCouple` (`null` when solo), `useCreateCouple`,
  `useRegenerateInvite`, `useInvitePreview`, `useJoinCouple`, `useLeaveCouple`. Joining and leaving
  invalidate every other query, so partner-dependent lists (places, dates) refetch; key them under
  their own first segment, not `["couple"]`.
- Pages: `/us` (partner, invite, leave flow), `/join` (type a code), `/join/[code]` (link landing).
  The home page shows a welcome card (create, join, or "Skip, explore solo", remembered in
  localStorage) until the user is in a couple.
- `DownloadMyData` (`@/components/download-my-data`) is on the leave flow and the Me page.
- `@/test/query` has `renderWithQuery`, `ok(...)` and `problem(status, code)` for component tests.
