import createClient, { type Middleware } from "openapi-fetch";
import type { paths } from "./schema";

/**
 * Typed client for the OurDate API, generated from `api/openapi.json`.
 * After changing the API, regenerate with `npm run gen:api` (see web/README.md).
 */

/** Returns the current access token, or nothing when signed out. */
export type AccessTokenProvider = () =>
  | string
  | null
  | undefined
  | Promise<string | null | undefined>;

// Must be a literal `process.env.NEXT_PUBLIC_*` access so Next.js inlines it at build time.
export const API_BASE_URL =
  process.env.NEXT_PUBLIC_API_URL ?? "http://localhost:8080";

export type ApiClientOptions = {
  baseUrl?: string;
  getAccessToken?: AccessTokenProvider;
  fetch?: (input: Request) => Promise<Response>;
};

function bearerAuth(getAccessToken: AccessTokenProvider): Middleware {
  return {
    async onRequest({ request }) {
      const token = await getAccessToken();
      if (token) request.headers.set("Authorization", `Bearer ${token}`);
      return request;
    },
    onResponse({ request, response }) {
      // The API refused our token (expired, or the account is gone): the session is over.
      if (response.status === 401 && request.headers.has("Authorization")) unauthorizedHandler?.();
      return response;
    },
  };
}

let unauthorizedHandler: (() => void) | null = null;

/** Called when the API rejects the bearer token. AuthGate signs the user out. */
export function setUnauthorizedHandler(handler: (() => void) | null) {
  unauthorizedHandler = handler;
}

export function createApiClient(options: ApiClientOptions = {}) {
  const client = createClient<paths>({
    baseUrl: options.baseUrl ?? API_BASE_URL,
    fetch: options.fetch,
  });
  if (options.getAccessToken) client.use(bearerAuth(options.getAccessToken));
  return client;
}

let accessTokenProvider: AccessTokenProvider | null = null;

/**
 * Hook for auth: set once the session is known (see src/lib/auth/session.ts) so the shared
 * `api` client sends `Authorization: Bearer <token>`. Pass `null` on sign-out.
 */
export function setAccessTokenProvider(provider: AccessTokenProvider | null) {
  accessTokenProvider = provider;
}

/** Shared client. Attaches a bearer token when a provider is set. */
export const api = createApiClient({
  getAccessToken: () => accessTokenProvider?.(),
});

export type { paths };
