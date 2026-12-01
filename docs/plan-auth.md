# Plan: Auth and users

## Decisions
- **Provider**: Supabase Auth with Google sign-in and email magic link. Free email sending (rate-limited) is enough for the MVP.
- **Flow**: Next.js handles the login UI via Supabase and sends the access token to the API. Spring Boot validates it as an OAuth2 resource server (`spring-security-oauth2-resource-server`, JWKS URL). No custom token code.
- **Why not Auth.js**: its session cookie belongs to Next.js, so Spring can't verify it without minting a second JWT.
- **Profile**: display name and optional avatar (Google photo, else initials). No other required data. A couple has no name or photo.
- **Our `user` table**: keyed by the Supabase `auth.users` id. Created lazily on first authenticated request.
- **Account deletion**: "Delete my account and data" action. It leaves the couple first (the rules in `plan-couples.md` apply), then erases the user's personal data.
- **Privacy**: privacy policy page. The UI states plainly that a partner sees your favorites and want-to-go places. Location is used only while the map is open and is never stored.

## Build order
1. Supabase project + local CLI, Google OAuth config.
2. Spring security config (JWT validation) and the `user` table + lazy provisioning.
3. Login UI, session handling, display name and avatar.
4. Account deletion, privacy page.

## Verification
- A request without a valid JWT gets 401. A valid one provisions the user once.
- Deleting an account removes personal data and leaves any couple first.

## Deferred (v2)
Other OAuth providers, profile editing beyond name and avatar.
