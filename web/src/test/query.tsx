import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render } from "@testing-library/react";
import type { ReactElement } from "react";

/** Renders inside a fresh QueryClient with retries off. */
export function renderWithQuery(ui: ReactElement) {
  const client = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return { client, ...render(<QueryClientProvider client={client}>{ui}</QueryClientProvider>) };
}

/** A successful openapi-fetch result. */
export function ok<T>(data: T, status = 200) {
  return { data, response: new Response(null, { status }) };
}

/** A failed openapi-fetch result with an API problem body. */
export function problem(status: number, code: string) {
  return {
    error: { status, code, detail: code },
    response: new Response(null, { status }),
  };
}
