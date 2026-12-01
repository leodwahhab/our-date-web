import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ok, problem, renderWithQuery } from "@/test/query";
import { Welcome, WELCOME_DISMISSED_KEY } from "./welcome";

const mocks = vi.hoisted(() => ({ get: vi.fn(), post: vi.fn(), push: vi.fn() }));

vi.mock("@/lib/api/client", () => ({ api: { GET: mocks.get, POST: mocks.post } }));
vi.mock("next/navigation", () => ({ useRouter: () => ({ push: mocks.push }) }));

const me = { id: "a", displayName: "Ana", createdAt: "2026-12-01T10:00:00Z" };

function apiAnswers(couple: ReturnType<typeof ok> | ReturnType<typeof problem>) {
  mocks.get.mockImplementation((path: string) =>
    Promise.resolve(path === "/api/me" ? ok(me) : couple),
  );
}

describe("Welcome", () => {
  beforeEach(() => {
    mocks.get.mockReset();
    mocks.post.mockReset();
    mocks.push.mockReset();
    window.localStorage.removeItem(WELCOME_DISMISSED_KEY);
  });

  it("offers the three choices to someone without a couple", async () => {
    apiAnswers(problem(404, "not_in_couple"));
    renderWithQuery(<Welcome />);

    expect(await screen.findByRole("heading", { name: "Welcome, Ana!" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Create our couple" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "I have an invite code" })).toHaveAttribute("href", "/join");
    expect(screen.getByRole("button", { name: "Skip, explore solo" })).toBeInTheDocument();
  });

  it("creates the couple and goes to Us", async () => {
    apiAnswers(problem(404, "not_in_couple"));
    mocks.post.mockResolvedValue(ok({ id: "c1", createdAt: "2026-12-01T10:00:00Z" }, 201));
    renderWithQuery(<Welcome />);

    await userEvent.click(await screen.findByRole("button", { name: "Create our couple" }));

    await vi.waitFor(() => expect(mocks.push).toHaveBeenCalledWith("/us"));
    expect(mocks.post).toHaveBeenCalledWith("/api/couple");
  });

  it("stays hidden for someone in a couple", async () => {
    apiAnswers(ok({ id: "c1", createdAt: "2026-12-01T10:00:00Z" }));
    renderWithQuery(<Welcome />);

    await vi.waitFor(() => expect(mocks.get).toHaveBeenCalledWith("/api/couple"));
    expect(screen.queryByRole("heading", { name: /welcome/i })).not.toBeInTheDocument();
  });

  it("remembers Skip", async () => {
    apiAnswers(problem(404, "not_in_couple"));
    renderWithQuery(<Welcome />);

    await userEvent.click(await screen.findByRole("button", { name: "Skip, explore solo" }));

    expect(screen.queryByRole("heading", { name: /welcome/i })).not.toBeInTheDocument();
    expect(window.localStorage.getItem(WELCOME_DISMISSED_KEY)).toBe("1");
  });
});
