# Deploy

`main` deploys to production. PRs get Vercel previews. There is no staging.

| Piece | Host | Built from |
|---|---|---|
| Web | Vercel | `web/` (Next.js, auto-detected) |
| API | Render (free web service) | `api/Dockerfile`, via `render.yaml` |
| Database + Auth | Supabase (free) | Flyway migrations run by the API on startup |

CI (`.github/workflows/`) runs on path filters: `web.yml` for `web/**`, `api.yml` for `api/**`.

## One-time setup

### 1. Supabase project

1. Create a project at supabase.com and note the project ref and database password.
2. **Connect > Session pooler**: use it for the API. Render has no IPv6, so the direct connection
   host won't work. Don't use the transaction pooler (port 6543): Flyway and Hibernate need session
   semantics.
3. **Authentication > URL configuration**: set the Site URL to the Vercel production URL, and add
   `https://*.vercel.app/**` (previews) and `http://localhost:3000/**` to the redirect URLs.
4. **Project settings > API**: copy the project URL and the anon (publishable) key for Vercel.
5. **Authentication > Sign In / Providers**: keep **Email** on (magic link; the built-in sender is
   rate-limited but enough for the MVP) and turn on **Google** with the client from
   [Google sign-in](#google-sign-in) below.
6. **Project settings > Data API**: turn the Data API off. The Spring API is the only database
   client; migrations also enable RLS with no policies on every table, so the anon key can read
   nothing even if the Data API stays on.
7. **Authentication > Emails > Magic Link**: the default template works. The web app passes
   `/auth/callback` as the redirect, so it must match the redirect URLs from step 3.

### 2. Render service (API)

1. In Render, **New > Blueprint**, pick this repo. Render reads `render.yaml` and creates
   `ourdate-api`.
2. Fill in the env vars it prompts for:

   | Var | Value |
   |---|---|
   | `DATABASE_URL` | `jdbc:postgresql://<pooler-host>:5432/postgres?sslmode=require` |
   | `DATABASE_USERNAME` | `postgres.<project-ref>` |
   | `DATABASE_PASSWORD` | the database password |
   | `SUPABASE_JWKS_URL` | `https://<project-ref>.supabase.co/auth/v1/.well-known/jwks.json` |
   | `SUPABASE_JWT_ISSUER` | `https://<project-ref>.supabase.co/auth/v1` (tokens with another `iss` are rejected) |
   | `SUPABASE_URL` | `https://<project-ref>.supabase.co` |
   | `SUPABASE_SERVICE_ROLE_KEY` | the service role / secret key (**Project settings > API keys**). Used only to delete the auth account on "Delete my account". If unset, the API logs a warning and the auth user must be deleted by hand in **Authentication > Users**. Never put it in Vercel. |
   | `CORS_ALLOWED_ORIGINS` | the Vercel production URL, e.g. `https://ourdate.vercel.app` (comma-separated for more) |

3. The health check is `/actuator/health`. Render deploys `main` only after its GitHub checks pass
   (`autoDeployTrigger: checksPass`), and only when `api/**` changed (`buildFilter`).
4. Free instances sleep when idle, so the first request after a while is slow. That's accepted.

Preview deployments of the web app call the production API. If a preview needs to make browser
calls, add its URL to `CORS_ALLOWED_ORIGINS`.

### 3. Vercel project (web)

1. **Add New > Project**, import this repo, and set **Root Directory** to `web`. The framework
   (Next.js) and build command are detected. No `vercel.json` is needed.
2. Production branch: `main`. Leave PR previews on.
3. Under **Settings > Git**, turn on skipping deployments when nothing in the root directory
   changed, so API-only commits don't redeploy the web app.
4. Env vars (Production and Preview):

   | Var | Value |
   |---|---|
   | `NEXT_PUBLIC_API_URL` | the Render URL, e.g. `https://ourdate-api.onrender.com` |
   | `NEXT_PUBLIC_SUPABASE_URL` | `https://<project-ref>.supabase.co` |
   | `NEXT_PUBLIC_SUPABASE_ANON_KEY` | the anon (publishable) key |

   `NEXT_PUBLIC_*` values are baked in at build time. Redeploy after changing them.

### 4. Google sign-in

One Google OAuth client serves production. Local dev can use the same client or a separate one.

1. In the [Google Cloud console](https://console.cloud.google.com/), create (or pick) a project.
2. **APIs & Services > OAuth consent screen**: user type **External**, app name "OurDate", your
   support email, and the scopes `openid`, `.../auth/userinfo.email`, `.../auth/userinfo.profile`.
   While the app is in "Testing", only listed test users can sign in. Publish it for everyone.
3. **APIs & Services > Credentials > Create credentials > OAuth client ID**, type **Web application**:
   - Authorized JavaScript origins: the Vercel production URL and `http://localhost:3000`.
   - Authorized redirect URIs (Supabase receives the Google callback, not the web app):
     - `https://<project-ref>.supabase.co/auth/v1/callback`
     - `http://127.0.0.1:54321/auth/v1/callback` (local Supabase CLI)
4. Production: paste the client ID and secret into Supabase **Authentication > Sign In / Providers >
   Google**.
5. Local: `cp supabase/.env.example supabase/.env` and fill in
   `SUPABASE_AUTH_EXTERNAL_GOOGLE_CLIENT_ID` and `SUPABASE_AUTH_EXTERNAL_GOOGLE_SECRET`. `supabase/config.jsonc`
   reads them with `env()`, so no secret is committed. Restart with `npx supabase stop && npx supabase start`.
   Without them, the Google button fails locally but the magic link still works: local emails land in
   Mailpit at http://127.0.0.1:54324.

The flow: the web app calls `signInWithOAuth` (or `signInWithOtp` for the magic link) with
`redirectTo = <site>/auth/callback`; Supabase handles Google and redirects back with a `code`; the
callback route exchanges it for a session cookie.

### 5. GitHub

Protect `main` and require the `web` and `api` checks on PRs.
Since both workflows use path filters, mark them required only if every PR touches both paths, or
leave them optional and rely on review.
