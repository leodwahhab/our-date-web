# Plan: UX/UI design

Brief for designing and implementing the OurDate UI. The visual design lives in a Claude Design prototype (see section 9), which is the **source of truth for look and feel**. It is implemented in `web/` (Next.js, Tailwind CSS, shadcn/ui). Where this document and the prototype disagree on visuals, the prototype wins. Product rules live in the other `plan-*.md` files.

## 1. Principles
- **Mobile-first**: design for a ~390px phone. On desktop, the map fills the screen and bottom sheets become a 400px left side panel.
- **Map-first**: the map is the home screen. Everything else opens over it.
- **Dark mode only** for the MVP. Build all colors as tokens so a light theme can be added later.
- **Warm and romantic, but restrained.** Markers are the only saturated things on the map.
- **WCAG 2.1 AA**: contrast in dark mode, full keyboard operation on desktop, visible focus, labels on icon-only buttons, no meaning carried by color alone.

## 2. Brand
- **Name**: **OurDate** (one word, in text and in the wordmark).
- **Source logo**: `logo.jpg` in the repo root. A red heart-shaped map pin with a dark-grey dashed route looping through it, a small yellow sparkle, and a yellow heart on the wordmark. It is on a white background, so it is a brand source only.
- **App version**: make a transparent SVG where the dashed route and the "Our" part are off-white, the heart stays red, and the yellow accents are unchanged. The wordmark reads "OurDate". The PWA and app icon is the heart-pin glyph alone.

## 3. Design tokens
**Color**
| Role | Value |
|---|---|
| Background | `#1c1d21` |
| Card / surface | `#26282d` |
| Raised surface | `#2f3238` |
| Brand / primary action / joint-visited pins | logo red ~`#ef4444` |
| Highlight (favorites, selected place, route line, sparkle moments) | warm yellow ~`#fbbf24` |
| Text | off-white; muted grey for secondary text. Pure white only for the highest emphasis. |
| Destructive (leave couple, delete account) | deeper red, always with a text label, distinct from the brand red |

Meaning: red = "us / together", yellow = "attention / your pick". Verify every text and icon pair for AA contrast.

**Typography**: Nunito only. Headings 700 to 800, body 400 to 600.
**Shape**: rounded corners (cards 16px, sheets 24px top corners, pills fully round). **Elevation**: lighter surface plus a soft shadow, no hard borders. **Spacing**: 4px base scale. **Motion**: short (150 to 250ms) ease-out transitions, and the sheet moves between snap points with a spring. Respect `prefers-reduced-motion`.

## 4. Layout and navigation
- **Bottom tab bar** (hidden when the sheet is full): **Map**, **Dates** (list of planned and past), **Us** (partner, invite, shared favorites and want-to-go list), **Me** (profile, privacy, account).
- **Map screen**: floating search pill at the top with category chips (Restaurants, Bars, Clubs, Parks, Theaters, Cafes, ...) under it. A layer toggle and legend button sit on the right.
- **One bottom sheet** with 3 snap points (peek, half, full) used for place details, the date editor and lists. Drag down or tap the map to dismiss.
- **Desktop**: the sheet becomes a 400px left panel. Tabs move to a slim left rail.

## 5. Marker and legend spec
| Thing | Who sees it | Marker |
|---|---|---|
| Joint visited | Both | Filled red pin with a heart |
| Planned date stop | Both | Red outline pin with a calendar glyph |
| Favorite | Owner and partner | Heart icon |
| Want to go | Owner and partner | Bookmark icon |
| Solo visited | Owner only | Visited pin with a dashed outline |
| Plain POI | Everyone | Small category icon |

Each type differs in shape or icon, not only color. Precedence when several apply: planned > joint visited > favorite/want-to-go > solo visited > plain. A small initials or color badge shows which partner set a favorite or want-to-go. Cluster on zoom-out, and provide layer toggles per marker type. The route line is yellow and dashed, echoing the logo.

**Basemap**: dark, desaturated style (dark-grey land, slightly lighter roads, muted labels, no strong colors) from the free OSM tile provider.

## 6. Screen inventory
Each screen needs designs for **default, empty, loading and error** states.

1. **Welcome / onboarding**: display name, "Create our couple", "I have an invite code", and a visible "Skip, explore solo".
2. **Map home**: map, search pill, chips, markers, legend and toggles.
3. **Place sheet**: name, category, address, actions (Favorite, Want to go, I've been here, Add to a date), your visit history with rating and the couple-private note, and the partner's favorite or want-to-go badge.
4. **Log a visit**: optional past date, with-partner toggle, 1 to 5 rating, couple-private note.
5. **Date editor**: title, date and time, ordered stops (drag to reorder), travel mode, route preview on the map, "Open in Google Maps".
6. **Dates list**: upcoming and past, with a "Did this happen?" prompt for past planned dates (confirm or cancel).
7. **Us**: partner info, invite link and code (copy and share, regenerate), the shared favorites and want-to-go list, and the leave flow.
8. **Leave couple flow**: plain-language explanation of what each person keeps, a JSON export offer, and a confirmation step.
9. **Me**: profile (name, avatar), privacy policy, a note that your partner sees your favorites and want-to-go places, delete account.
10. **Join with invite**: the code or link landing, success, and the "Leave your current couple first" error.

## 7. Key flows
1. **Onboarding**: login -> welcome -> create couple (share invite) or join with code, or skip -> map. Empty states always show one next action (e.g. "Search a place you love and add it to your favorites").
2. **Favorite a place**: tap a POI -> sheet -> Favorite or Want to go -> marker changes immediately.
3. **Log a visit**: sheet -> I've been here -> (optional date, rating, note) -> solo visited marker.
4. **Plan a date**: Add to a date (or Dates -> New) -> add and reorder stops -> pick time and mode -> route drawn -> save.
5. **Confirm a date**: past planned date shows "Did this happen?" -> confirm (visits created for both, markers turn to joint visited) or cancel.
6. **Create or join a couple**: Us -> invite -> partner joins -> shared favorites appear.
7. **Leave a couple**: Us -> Leave -> explanation -> optional export -> confirm.

## 8. Microcopy
Warm and light, first person plural ("our map", "our dates", "Plan something for us"). Short sentences. Hearts only where meaningful, no emoji spam. Serious actions (leave couple, delete account) use clear, plain wording that states exactly what happens to whose data.

## 9. Design source and implementation
The design was created in Claude Design from this plan:
- **Project**: https://claude.ai/design/p/b838013f-8bc4-4b27-917c-48e58fb28f76?file=OurDate+Prototype.dc.html
- **Main file**: `OurDate Prototype.dc.html`
- **Imported by it**: `support.js` (read it too)

**Implementation prompt**
> Use the claude_design MCP (https://api.anthropic.com/v1/design/mcp, auth via `/design-login`) to import this project: the URL above. Focus on `OurDate Prototype.dc.html` and also read `support.js`, which it imports. The whole project is readable. Implement `OurDate Prototype.dc.html` in `web/`.

**Rules for implementing from the prototype**
1. Read the prototype and `support.js` first. Extract its colors, type, radii, spacing, component structure and screen flow before writing UI code.
2. Map what it shows onto this stack: Tailwind CSS tokens (section 3), shadcn/ui primitives, and MapLibre for the map, instead of copying its markup or runtime verbatim.
3. Check the result against sections 4 to 7: the screen inventory, flows, marker spec and states (empty, loading, error). If the prototype omits a screen or state, build it from this plan using the same visual language and flag the gap.
4. Keep the product rules from the other plans (visibility, couple, dates) authoritative, even where the prototype mocks the data differently.
5. Record any deliberate deviation from the prototype at the end of this file.

**Deviations from the prototype**
_None yet._

## 10. Deferred (v2)
Light theme, couple name and photo, onboarding illustrations, localization, photo galleries on places.
