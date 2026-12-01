import { defineConfig, devices } from "@playwright/test";

/**
 * One smoke test (docs/plan-platform.md): sign in, create our couple, plan a date. It needs no
 * backend: the browser's calls to our API and Supabase are mocked with page.route, and
 * e2e/fake-supabase.mjs answers the few auth calls the Next.js server makes itself.
 *
 * Ports are off the defaults (3000 / 8080 / 54321) so it can run next to a dev setup, and servers
 * are never reused (another app on the same port would be tested by mistake).
 */
const WEB_PORT = 3157;
const FAKE_SUPABASE_PORT = 3159;
/** Nothing listens here: every request to it is mocked in the test. */
export const E2E_API_URL = "http://127.0.0.1:3158";

export default defineConfig({
  testDir: "./e2e",
  fullyParallel: false,
  workers: 1,
  forbidOnly: !!process.env.CI,
  retries: process.env.CI ? 1 : 0,
  reporter: process.env.CI ? [["github"], ["html", { open: "never" }]] : "list",
  timeout: 90_000,
  expect: { timeout: 15_000 },
  use: {
    baseURL: `http://localhost:${WEB_PORT}`,
    trace: "retain-on-failure",
    viewport: { width: 390, height: 844 },
  },
  projects: [{ name: "chromium", use: { ...devices["Desktop Chrome"], viewport: { width: 390, height: 844 } } }],
  webServer: [
    {
      command: "node e2e/fake-supabase.mjs",
      url: `http://127.0.0.1:${FAKE_SUPABASE_PORT}/health`,
      env: { FAKE_SUPABASE_PORT: String(FAKE_SUPABASE_PORT) },
      reuseExistingServer: false,
    },
    {
      command: `npm run dev -- --port ${WEB_PORT}`,
      url: `http://localhost:${WEB_PORT}/login`,
      timeout: 180_000,
      reuseExistingServer: false,
      env: {
        NEXT_E2E: "1",
        NEXT_PUBLIC_API_URL: E2E_API_URL,
        NEXT_PUBLIC_SUPABASE_URL: `http://127.0.0.1:${FAKE_SUPABASE_PORT}`,
        NEXT_PUBLIC_SUPABASE_ANON_KEY: "e2e-anon-key",
        NEXT_PUBLIC_MAP_STYLE_URL: `http://127.0.0.1:${FAKE_SUPABASE_PORT}/style.json`,
        NEXT_PUBLIC_DEFAULT_CENTER: "-23.5505,-46.6333",
      },
    },
  ],
});
