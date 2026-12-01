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

## Implementation notes (for later plans)

**API (`com.ourdate.api.user`)**
- Current user in a controller: add a `CurrentUser user` parameter (`user.id()` is the
  `app_user.id` / Supabase user id). It is resolved from the JWT and hidden from OpenAPI. By the
  time a controller runs, the `app_user` row exists (`UserProvisioningFilter` provisions it right
  after bearer authentication).
- User-owned tables reference `app_user(id)`. Use `ON DELETE CASCADE` for plain ownership.
- Every new table runs `ALTER TABLE <name> ENABLE ROW LEVEL SECURITY;` (no policies), so the
  Supabase Data API with the public anon key can't read it. The API owns the tables and bypasses RLS.
- Token checks (`SecurityConfig`): ES256/RS256 via `SUPABASE_JWKS_URL`, `aud` = `authenticated`,
  optional `iss` (`SUPABASE_JWT_ISSUER`), uuid `sub`.

**Account deletion hook**
- `DELETE /api/me` -> `AccountDeletionService`: in one transaction, every `UserDeletionListener`
  bean runs (`@Order` order) while the user's rows still exist, then `app_user` is deleted (cascades
  follow). Any exception rolls it all back. After commit, the Supabase auth user is deleted through
  the Admin API if `SUPABASE_SERVICE_ROLE_KEY` is set (otherwise a warning is logged).
- Couples: implement `UserDeletionListener` with `@Order(Ordered.HIGHEST_PRECEDENCE)` and run the
  normal leave flow (`plan-couples.md`) in `beforeUserDeleted(userId)`. Do not swallow errors.
- Other features need a listener only when cascade isn't enough (data shown to someone else,
  moved, or anonymized).
- Known limit: Supabase access tokens stay valid until they expire (1 hour). A request made with an
  old token after deletion would provision a fresh, empty `app_user`. The web app signs out right
  after deleting, so this needs a deliberately replayed token.

**Web**
- Public pages: `/login`, `/auth/*`, `/privacy` (`isPublicPath` in `src/lib/auth/paths.ts`).
  Everything else is gated by `src/proxy.ts` (redirect to `/login?next=...`).
- Signed-in pages go in `src/app/(app)/`. Its layout wraps them in `AuthGate` (sets the API token
  provider, redirects when the session ends) and the header with `UserBadge`.
- Call the API with `api` from `@/lib/api/client` inside TanStack Query hooks, using `unwrap` /
  `expectOk` from `@/lib/api/errors`. Profile hooks: `useMe`, `useUpdateDisplayName`,
  `useDeleteAccount` (`@/lib/me`).
- Browser Supabase client: `getSupabaseBrowserClient()` (`@/lib/supabase/client`). Only call it in
  effects and event handlers, never during render (the build has no Supabase env).
- `Avatar` (`@/components/avatar`): Google photo, else initials.
