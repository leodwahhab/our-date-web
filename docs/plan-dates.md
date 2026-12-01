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
