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

### 4. GitHub

Protect `main` and require the `web` and `api` checks on PRs.
Since both workflows use path filters, mark them required only if every PR touches both paths, or
leave them optional and rely on review.
