import { expect, test, type Page, type Route } from "@playwright/test";
import { E2E_API_URL } from "../playwright.config";

/**
 * Smoke test (docs/plan-platform.md): sign in with a magic link, create our couple, plan a date.
 * Our API is mocked here (an in-memory couple and dates); Supabase's browser calls too. The
 * magic-link callback and the proxy's session check go to e2e/fake-supabase.mjs.
 */

const ME = { id: "8f6b2c4e-0d1a-4c55-9a6e-2b1f3c4d5e6f", displayName: "Ana", email: "ana@example.com" };
const NOW = new Date().toISOString();
const CAFE = {
  provider: "osm",
  providerId: "N4940939102",
  name: "Menta Café",
  lat: -23.5632,
  lon: -46.6561,
  category: "CAFE",
  address: "Alameda Santos, 1490",
};

type Json = Record<string, unknown>;

/** A tiny in-memory version of our API, enough for this flow. */
async function mockApi(page: Page) {
  const state = { couple: null as Json | null, dates: [] as Json[], places: [] as Json[] };
  const calls: string[] = [];

  await page.route(`${E2E_API_URL}/**`, async (route: Route) => {
    const request = route.request();
    const { pathname } = new URL(request.url());
    const method = request.method();
    const cors = { "access-control-allow-origin": "*", "access-control-allow-headers": "*", "access-control-allow-methods": "*" };
    const json = (status: number, body: unknown) =>
      route.fulfill({
        status,
        headers: { ...cors, "content-type": status >= 400 ? "application/problem+json" : "application/json" },
        body: JSON.stringify(body),
      });
    if (method === "OPTIONS") return route.fulfill({ status: 204, headers: cors });
    calls.push(`${method} ${pathname}`);
    expect(request.headers()["authorization"], `${method} ${pathname} sends the session token`).toMatch(/^Bearer /);
    const body = () => request.postDataJSON() as Json;

    if (method === "GET" && pathname === "/api/me") return json(200, { ...ME, createdAt: NOW });
    if (method === "GET" && pathname === "/api/couple")
      return state.couple ? json(200, state.couple) : json(404, { status: 404, code: "not_in_couple" });
    if (method === "POST" && pathname === "/api/couple") {
      state.couple = {
        id: "c1",
        createdAt: NOW,
        invite: { code: "K7M2QX9P", expired: false, expiresAt: new Date(Date.now() + 7 * 864e5).toISOString() },
      };
      return json(201, state.couple);
    }
    if (method === "GET" && pathname === "/api/markers") return json(200, { places: [] });
    if (method === "GET" && pathname === "/api/visits") return json(200, { visits: [] });
    if (method === "GET" && pathname === "/api/routes/modes") return json(200, { modes: ["WALK", "DRIVE"] });
    if (method === "GET" && pathname === "/api/places/search") return json(200, { results: [CAFE] });
    if (method === "POST" && pathname === "/api/places") {
      const place = { id: `p${state.places.length + 1}`, ...body() };
      state.places.push(place);
      return json(200, place);
    }
    if (method === "GET" && pathname === "/api/dates") return json(200, { dates: state.dates });
    if (method === "POST" && pathname === "/api/dates") {
      const fields = body();
      const date = {
        id: `d${state.dates.length + 1}`,
        title: fields.title,
        startsAt: fields.startsAt,
        status: "PLANNED",
        travelMode: fields.travelMode,
        shared: state.couple !== null,
        awaitingConfirmation: false,
        stops: (fields.stopPlaceIds as string[]).map((id, position) => ({
          position,
          place: state.places.find((p) => p.id === id),
        })),
        notes: [],
        createdBy: { id: ME.id, displayName: ME.displayName },
        updatedBy: { id: ME.id, displayName: ME.displayName },
        createdAt: NOW,
        updatedAt: NOW,
      };
      state.dates.push(date);
      return json(201, date);
    }
    const dateMatch = pathname.match(/^\/api\/dates\/([^/]+)$/);
    if (method === "GET" && dateMatch) {
      const date = state.dates.find((d) => d.id === dateMatch[1]);
      return date ? json(200, date) : json(404, { status: 404, code: "date_not_found" });
    }
    return json(404, { status: 404, code: "not_mocked", detail: `${method} ${pathname}` });
  });

  return { state, calls };
}

test("sign in, create our couple and plan a date", async ({ page }) => {
  const api = await mockApi(page);
  // Supabase from the browser: sending the magic link.
  const otp: Json[] = [];
  await page.route("**/auth/v1/otp**", (route) => {
    otp.push(route.request().postDataJSON() as Json);
    return route.fulfill({ status: 200, contentType: "application/json", body: "{}" });
  });

  // Signed out: the app sends us to the login page.
  await page.goto("/");
  await expect(page).toHaveURL(/\/login/);

  // Sign in with a magic link.
  await page.getByLabel("Email").fill(ME.email);
  await page.getByRole("button", { name: "Email me a sign-in link" }).click();
  await expect(page.getByRole("heading", { name: "Check your email" })).toBeVisible();
  expect(otp[0]).toMatchObject({ email: ME.email });

  // "Open" the link from the email: the callback exchanges the code and lands on our map.
  await page.goto("/auth/callback?code=e2e-code&next=/");
  await expect(page).toHaveURL(/\/$/);
  await expect(page.getByRole("heading", { name: "Welcome, Ana!" })).toBeVisible();

  // Create our couple: the Us page shows the invite to share.
  await page.getByRole("button", { name: "Create our couple" }).click();
  await expect(page).toHaveURL(/\/us$/);
  await expect(page.getByText("K7M2-QX9P").first()).toBeVisible();
  expect(api.calls).toContain("POST /api/couple");

  // Plan a date.
  await page.getByRole("navigation", { name: "Main" }).getByRole("link", { name: "Dates" }).click();
  await expect(page.getByRole("heading", { name: "Our dates" })).toBeVisible();
  await page.getByRole("link", { name: "Plan our first date" }).click();
  await expect(page).toHaveURL(/\/dates\/new$/);

  await page.getByRole("textbox", { name: "What are we doing?" }).fill("Coffee and a walk");
  await page.getByRole("combobox", { name: "Search places" }).fill("Menta");
  await page.getByRole("option", { name: /Menta Café/ }).click();
  await expect(page.getByRole("list", { name: "Stops, in order" })).toContainText("Menta Café");
  await expect(page.getByRole("link", { name: /Open in Google Maps/ })).toHaveAttribute(
    "href",
    /destination=-23\.5632%2C-46\.6561&travelmode=walking/,
  );

  await page.getByRole("button", { name: "Save our date" }).click();
  await expect(page).toHaveURL(/\/dates\/d1$/);
  await expect(page.getByRole("textbox", { name: "What are we doing?" })).toHaveValue("Coffee and a walk");
  expect(api.state.dates).toHaveLength(1);
  expect(api.state.dates[0]).toMatchObject({ title: "Coffee and a walk", shared: true, travelMode: "WALK" });

  // It's in our list of upcoming dates.
  await page.goto("/dates");
  const comingUp = page.getByRole("region", { name: "Coming up" }).or(
    page.locator("section", { has: page.getByRole("heading", { name: "Coming up" }) }),
  );
  await expect(comingUp.getByRole("link", { name: "Coffee and a walk" })).toBeVisible();
  await expect(comingUp).toContainText("Menta Café");
});
