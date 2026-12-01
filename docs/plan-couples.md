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
