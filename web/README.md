# OurDate web

Next.js app. See the repo root README for setup.

```bash
npm install
npm run dev        # http://localhost:3000
npm run lint
npm run typecheck
npm test
npm run build
```

## Smoke test (Playwright)

One end-to-end test: sign in with a magic link, create our couple, plan a date. It needs no
backend: the browser's calls to our API and Supabase are mocked with `page.route`, and
`e2e/fake-supabase.mjs` answers the auth calls the Next.js server makes itself. It starts its own
`next dev` on port 3157 (fake Supabase on 3159).

```bash
npx playwright install chromium   # once
npm run test:e2e
```

CI runs it in the `e2e` job of `.github/workflows/web.yml`, separate from `check`.
