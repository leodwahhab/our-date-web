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

One end-to-end test: sign in with a password, create our couple, plan a date. It needs no
backend: the browser's calls to our API (sign-in included) are mocked with `page.route`, and
`e2e/fake-tiles.mjs` serves a blank map style. It starts its own
`next dev` on port 3157 (fake map tiles on 3159).

```bash
npx playwright install chromium   # once
npm run test:e2e
```

CI runs it in the `e2e` job of `.github/workflows/web.yml`, separate from `check`.
