# Plan: Platform

Monorepo, tooling, CI/CD, hosting, testing. Scope: MVP, English only.

## Context
"Our Date" is a web app for couples to plan dates on a shared map. The repo is greenfield. Each user owns their data, and a couple (max 2 people) adds shared views. See the other `plan-*.md` files for domain detail.

## Decisions
- **Monorepo layout**: `web/` (Next.js), `api/` (Java 25, Spring Boot, Maven), `docs/`, plus a `docker-compose` for local dev.
- **Frontend**: Next.js, TanStack Query (refetch on window focus; no websockets), English only.
- **PWA**: installable (manifest + icons), online-only, no offline map or data caching.
- **API**: Spring Boot is the only DB client. JDBC with JPA or jOOQ, Flyway migrations, no Supabase RLS.
- **Database**: Supabase Postgres (free tier). Local dev uses the Supabase CLI.
- **API contract**: springdoc generates OpenAPI. The web app generates a typed client (`openapi-typescript` + `openapi-fetch`). CI fails if the generated code is stale.
- **Hosting**: Vercel (web, root dir `web/`), Render or Fly.io (API from `api/Dockerfile`; cold starts are acceptable), Supabase free tier. `main` deploys to prod, PRs get Vercel previews, no staging.
- **CI**: GitHub Actions with path filters.
  - `web.yml` on `web/**`: install, lint, typecheck, test, build.
  - `api.yml` on `api/**`: `mvn verify` with Testcontainers.
- **Testing**: API integration tests (Testcontainers) for the couple and visibility rules. Web: Vitest + Testing Library on key flows, and one Playwright smoke test (login, create couple, add date). No coverage target.
- **Privacy**: short privacy policy page. No analytics or trackers (v2).

## Build order
1. Scaffold the monorepo: Maven API skeleton, Next.js app, docker-compose, local Supabase.
2. CI workflows and deploy wiring (Vercel, API host).
3. OpenAPI client generation and the CI staleness check.

## Verification
- `mvn verify` and the web test/build run green in CI on their own paths only.
- A push to `main` deploys web and API. A PR gets a Vercel preview.

## Deferred (v2)
Analytics, i18n, offline support, staging environment, coverage gates.
