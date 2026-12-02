# OurDate

A web app for couples to plan dates on a shared map.

## Layout

| Path | What |
|---|---|
| `web/` | Next.js app (TypeScript, Tailwind) |
| `api/` | Spring Boot API (Java 25, Maven) |
| `supabase/` | Optional local Supabase stack (only its Postgres is used) |
| `docs/` | Product and technical plans (`plan-*.md`) |
| `docker-compose.yml` | Local Postgres (and optionally the API) |

## Prerequisites

- Node 22+
- JDK 25
- Docker (for local Postgres and API integration tests)

## Local development

```bash
# Database (Postgres on 54322). Sign-in is handled by the API.
docker compose up db        # or: npx supabase start

# API
cd api && ./mvnw spring-boot:run      # http://localhost:8080

# Web
cd web && cp .env.example .env.local && npm install && npm run dev   # http://localhost:3000
```

## Checks

```bash
cd api && ./mvnw verify      # integration tests need Docker (Testcontainers)
cd web && npm run lint && npm run typecheck && npm test && npm run build
```

## Deploy

`main` deploys web to GitHub Pages (static export, `.github/workflows/web.yml`) and the API to Render (`render.yaml`). See [docs/deploy.md](docs/deploy.md) for the one-time setup.

## API contract

springdoc generates the OpenAPI spec, committed as `api/openapi.json`. The web app's typed client
(`web/src/lib/api/client.ts`, using `openapi-fetch`) reads types from the committed
`web/src/lib/api/schema.d.ts`. After changing any API endpoint or DTO:

```bash
cd api && ./mvnw verify        # or: ./mvnw test -Dtest=OpenApiSpecTest  (no database needed)
cd web && npm run gen:api
```

Commit both files. CI fails if either is stale.
