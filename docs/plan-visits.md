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
