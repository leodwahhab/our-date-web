import { screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { renderWithQuery } from "@/test/query";
import { AuthGate } from "./auth-gate";

const mocks = vi.hoisted(() => ({
  router: { replace: vi.fn<(url: string) => void>() },
  accessToken: null as string | null,
}));

vi.mock("next/navigation", () => ({ useRouter: () => mocks.router }));

vi.mock("@/lib/auth/session", () => ({
  getAccessToken: () => mocks.accessToken,
  clearSession: vi.fn(),
}));

describe("AuthGate", () => {
  beforeEach(() => {
    mocks.router.replace.mockReset();
    window.history.replaceState(null, "", "/us?tab=places");
  });

  it("shows the page when signed in", () => {
    mocks.accessToken = "token";
    renderWithQuery(<AuthGate>Our map</AuthGate>);

    expect(screen.getByText("Our map")).toBeInTheDocument();
    expect(mocks.router.replace).not.toHaveBeenCalled();
  });

  it("sends signed-out visitors to sign in, remembering the page", async () => {
    mocks.accessToken = null;
    renderWithQuery(<AuthGate>Our map</AuthGate>);

    expect(screen.queryByText("Our map")).not.toBeInTheDocument();
    await waitFor(() =>
      expect(mocks.router.replace).toHaveBeenCalledWith("/login?next=%2Fus%3Ftab%3Dplaces"),
    );
  });
});
