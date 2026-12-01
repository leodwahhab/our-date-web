import { describe, expect, it, vi } from "vitest";
import { createApiClient } from "./client";

function fakeFetch() {
  return vi.fn<(request: Request) => Promise<Response>>(async () =>
    Response.json({ status: "ok" }),
  );
}

describe("createApiClient", () => {
  it("calls the API under the base URL and parses the typed response", async () => {
    const fetch = fakeFetch();
    const client = createApiClient({ baseUrl: "https://api.test", fetch });

    const { data, error } = await client.GET("/api/ping");

    expect(error).toBeUndefined();
    expect(data?.status).toBe("ok");
    const request = fetch.mock.calls[0][0];
    expect(request.url).toBe("https://api.test/api/ping");
    expect(request.headers.get("Authorization")).toBeNull();
  });

  it("attaches the bearer token when a provider returns one", async () => {
    const fetch = fakeFetch();
    const client = createApiClient({
      baseUrl: "https://api.test",
      fetch,
      getAccessToken: async () => "token-123",
    });

    await client.GET("/api/ping");

    expect(fetch.mock.calls[0][0].headers.get("Authorization")).toBe(
      "Bearer token-123",
    );
  });

  it("sends no Authorization header when the provider returns nothing", async () => {
    const fetch = fakeFetch();
    const client = createApiClient({
      baseUrl: "https://api.test",
      fetch,
      getAccessToken: () => null,
    });

    await client.GET("/api/ping");

    expect(fetch.mock.calls[0][0].headers.get("Authorization")).toBeNull();
  });
});
