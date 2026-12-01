import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { LoginForm } from "./login-form";

const mocks = vi.hoisted(() => ({
  searchParams: new URLSearchParams(),
  signInWithGoogle: vi.fn<(next: string) => Promise<string | null>>(),
  sendMagicLink: vi.fn<(email: string, next: string) => Promise<string | null>>(),
}));

vi.mock("next/navigation", () => ({
  useSearchParams: () => mocks.searchParams,
}));

vi.mock("@/lib/auth/actions", () => ({
  signInWithGoogle: mocks.signInWithGoogle,
  sendMagicLink: mocks.sendMagicLink,
}));

describe("LoginForm", () => {
  beforeEach(() => {
    mocks.searchParams = new URLSearchParams();
    mocks.signInWithGoogle.mockReset().mockResolvedValue(null);
    mocks.sendMagicLink.mockReset().mockResolvedValue(null);
  });

  it("starts Google sign-in and returns to the requested page", async () => {
    mocks.searchParams = new URLSearchParams("next=/me");
    render(<LoginForm />);

    await userEvent.click(screen.getByRole("button", { name: /continue with google/i }));

    expect(mocks.signInWithGoogle).toHaveBeenCalledWith("/me");
  });

  it("ignores an off-site next parameter", async () => {
    mocks.searchParams = new URLSearchParams("next=https://evil.example");
    render(<LoginForm />);

    await userEvent.click(screen.getByRole("button", { name: /continue with google/i }));

    expect(mocks.signInWithGoogle).toHaveBeenCalledWith("/");
  });

  it("sends a magic link and asks the user to check their email", async () => {
    render(<LoginForm />);

    await userEvent.type(screen.getByLabelText("Email"), " ana@example.com ");
    await userEvent.click(screen.getByRole("button", { name: /email me a sign-in link/i }));

    expect(mocks.sendMagicLink).toHaveBeenCalledWith("ana@example.com", "/");
    expect(await screen.findByRole("status")).toHaveTextContent(
      "We sent a sign-in link to ana@example.com",
    );
  });

  it("shows the error when the magic link can't be sent", async () => {
    mocks.sendMagicLink.mockResolvedValue("Email rate limit exceeded");
    render(<LoginForm />);

    await userEvent.type(screen.getByLabelText("Email"), "ana@example.com");
    await userEvent.click(screen.getByRole("button", { name: /email me a sign-in link/i }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Email rate limit exceeded");
    await waitFor(() =>
      expect(screen.getByRole("button", { name: /email me a sign-in link/i })).toBeEnabled(),
    );
  });

  it("confirms a deleted account", () => {
    mocks.searchParams = new URLSearchParams("deleted=1");
    render(<LoginForm />);

    expect(screen.getByRole("status")).toHaveTextContent("Your account and data were deleted.");
  });

  it("explains a failed callback", () => {
    mocks.searchParams = new URLSearchParams("error=callback");
    render(<LoginForm />);

    expect(screen.getByRole("alert")).toHaveTextContent("sign-in link didn't work");
  });
});
