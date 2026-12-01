// A stand-in for Supabase Auth for the Playwright smoke test (no Docker, no network).
//
// The browser's calls are mocked in the test with page.route, but the Next.js server also talks to
// Supabase: the proxy verifies the session on every page request (getClaims -> GET /auth/v1/user)
// and /auth/callback exchanges the magic-link code for a session (POST /auth/v1/token). page.route
// can't see server-side requests, so this tiny server answers them. It also serves a blank map
// style so MapLibre doesn't need the internet.
import { createServer } from "node:http";

const PORT = Number(process.env.FAKE_SUPABASE_PORT ?? 3159);

export const E2E_USER = {
  id: "8f6b2c4e-0d1a-4c55-9a6e-2b1f3c4d5e6f",
  email: "ana@example.com",
  name: "Ana",
};

const b64url = (value) => Buffer.from(JSON.stringify(value)).toString("base64url");

function accessToken() {
  const now = Math.floor(Date.now() / 1000);
  // HS256 (symmetric): supabase-js verifies it by calling GET /auth/v1/user, answered below.
  return [
    b64url({ alg: "HS256", typ: "JWT" }),
    b64url({
      sub: E2E_USER.id,
      aud: "authenticated",
      role: "authenticated",
      email: E2E_USER.email,
      user_metadata: { full_name: E2E_USER.name },
      session_id: "e2e-session",
      iat: now,
      exp: now + 24 * 3600,
    }),
    Buffer.from("e2e-signature").toString("base64url"),
  ].join(".");
}

function user() {
  return {
    id: E2E_USER.id,
    aud: "authenticated",
    role: "authenticated",
    email: E2E_USER.email,
    app_metadata: { provider: "email" },
    user_metadata: { full_name: E2E_USER.name },
    created_at: "2026-12-01T00:00:00Z",
  };
}

function session() {
  const expiresIn = 24 * 3600;
  return {
    access_token: accessToken(),
    token_type: "bearer",
    expires_in: expiresIn,
    expires_at: Math.floor(Date.now() / 1000) + expiresIn,
    refresh_token: "e2e-refresh-token",
    user: user(),
  };
}

const STYLE = {
  version: 8,
  name: "e2e",
  sources: {},
  layers: [{ id: "background", type: "background", paint: { "background-color": "#1c1d21" } }],
};

const CORS = {
  "access-control-allow-origin": "*",
  "access-control-allow-headers": "*",
  "access-control-allow-methods": "GET,POST,PUT,DELETE,OPTIONS",
};

createServer((req, res) => {
  const url = new URL(req.url ?? "/", `http://127.0.0.1:${PORT}`);
  const send = (status, body) => {
    res.writeHead(status, { "content-type": "application/json", ...CORS });
    res.end(JSON.stringify(body));
  };
  if (process.env.FAKE_SUPABASE_DEBUG) console.log(`fake-supabase: ${req.method} ${url.pathname}${url.search}`);
  if (req.method === "OPTIONS") return send(204, {});
  if (url.pathname === "/health") return send(200, { ok: true });
  if (url.pathname === "/style.json") return send(200, STYLE);
  if (url.pathname === "/auth/v1/user") return send(200, user());
  if (url.pathname === "/auth/v1/token") return send(200, session());
  if (url.pathname === "/auth/v1/otp") return send(200, {});
  if (url.pathname === "/auth/v1/logout") return send(204, {});
  return send(404, { code: 404, msg: `fake-supabase: no ${req.method} ${url.pathname}` });
}).listen(PORT, "127.0.0.1", () => {
  console.log(`fake-supabase listening on http://127.0.0.1:${PORT}`);
});
