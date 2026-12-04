import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { LoginForm } from "./login-form";

const mocks = vi.hoisted(() => ({
  searchParams: new URLSearchParams(),
  signInWithPassword: vi.fn<(email: string, password: string) => Promise<string | null>>(),
  signUpWithPassword: vi.fn<(email: string, password: string, displayName?: string) => Promise<string | null>>(),
  assign: vi.fn<(url: string) => void>(),
  router: { replace: vi.fn<(url: string) => void>() },
  accessToken: null as string | null,
}));

vi.mock("next/navigation", () => ({
  useSearchParams: () => mocks.searchParams,
  useRouter: () => mocks.router,
}));

vi.mock("@/lib/auth/session", () => ({
  getAccessToken: () => mocks.accessToken,
}));

vi.mock("@/lib/auth/actions", () => ({
  signInWithPassword: mocks.signInWithPassword,
  signUpWithPassword: mocks.signUpWithPassword,
}));

async function fillIn(email: string, password: string) {
  await userEvent.type(screen.getByLabelText("Email"), email);
  await userEvent.type(screen.getByLabelText("Password"), password);
}

describe("LoginForm", () => {
  beforeEach(() => {
    mocks.searchParams = new URLSearchParams();
    mocks.signInWithPassword.mockReset().mockResolvedValue(null);
    mocks.signUpWithPassword.mockReset().mockResolvedValue(null);
    mocks.assign.mockReset();
    mocks.router.replace.mockReset();
    mocks.accessToken = null;
    vi.stubGlobal("location", { ...window.location, assign: mocks.assign });
  });

  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it("signs in and goes to the requested page", async () => {
    mocks.searchParams = new URLSearchParams("next=/me");
    render(<LoginForm />);

    await fillIn(" ana@example.com ", "secret123");
    await userEvent.click(screen.getByRole("button", { name: "Sign in" }));

    expect(mocks.signInWithPassword).toHaveBeenCalledWith("ana@example.com", "secret123");
    await waitFor(() => expect(mocks.assign).toHaveBeenCalledWith("/me"));
  });

  it("ignores an off-site next parameter", async () => {
    mocks.searchParams = new URLSearchParams("next=https://evil.example");
    render(<LoginForm />);

    await fillIn("ana@example.com", "secret123");
    await userEvent.click(screen.getByRole("button", { name: "Sign in" }));

    await waitFor(() => expect(mocks.assign).toHaveBeenCalledWith("/"));
  });

  it("shows the error when sign-in fails", async () => {
    mocks.signInWithPassword.mockResolvedValue("Invalid login credentials");
    render(<LoginForm />);

    await fillIn("ana@example.com", "wrong-password");
    await userEvent.click(screen.getByRole("button", { name: "Sign in" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Invalid login credentials");
    expect(screen.getByRole("button", { name: "Sign in" })).toBeEnabled();
    expect(mocks.assign).not.toHaveBeenCalled();
  });

  it("creates an account and signs in", async () => {
    render(<LoginForm />);

    await userEvent.click(screen.getByRole("button", { name: "Create an account" }));
    await userEvent.type(screen.getByLabelText("Your name"), " Ana Lima ");
    await fillIn("ana@example.com", "secret123");
    await userEvent.click(screen.getByRole("button", { name: "Create account" }));

    expect(mocks.signUpWithPassword).toHaveBeenCalledWith("ana@example.com", "secret123", "Ana Lima");
    await waitFor(() => expect(mocks.assign).toHaveBeenCalledWith("/"));
  });

  it("shows the error when the email is taken", async () => {
    mocks.signUpWithPassword.mockResolvedValue("An account with this email already exists. Sign in instead.");
    render(<LoginForm />);

    await userEvent.click(screen.getByRole("button", { name: "Create an account" }));
    await fillIn("ana@example.com", "secret123");
    await userEvent.click(screen.getByRole("button", { name: "Create account" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("already exists");
    expect(mocks.assign).not.toHaveBeenCalled();
  });

  it("skips the form when already signed in", async () => {
    mocks.accessToken = "token";
    mocks.searchParams = new URLSearchParams("next=/us");
    render(<LoginForm />);

    await waitFor(() => expect(mocks.router.replace).toHaveBeenCalledWith("/us"));
  });

  it("stays on the form when signed out", () => {
    render(<LoginForm />);

    expect(mocks.router.replace).not.toHaveBeenCalled();
  });

  it("confirms a deleted account", () => {
    mocks.searchParams = new URLSearchParams("deleted=1");
    render(<LoginForm />);

    expect(screen.getByRole("status")).toHaveTextContent("Your account and data were deleted.");
  });
});
