import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ok, problem, renderWithQuery } from "@/test/query";
import { JoinInvite } from "./join-invite";

const mocks = vi.hoisted(() => ({ get: vi.fn(), post: vi.fn() }));

vi.mock("@/lib/api/client", () => ({ api: { GET: mocks.get, POST: mocks.post } }));

const preview = {
  code: "K7M2QX9P",
  inviter: { displayName: "Ana Lima" },
  expiresAt: "2026-12-08T10:00:00Z",
};

describe("JoinInvite", () => {
  beforeEach(() => {
    mocks.get.mockReset();
    mocks.post.mockReset();
  });

  it("shows who invited you and joins", async () => {
    mocks.get.mockResolvedValue(ok(preview));
    mocks.post.mockResolvedValue(
      ok({
        id: "c1",
        createdAt: "2026-12-01T10:00:00Z",
        partner: { id: "a", displayName: "Ana Lima", joinedAt: "2026-12-01T10:00:00Z" },
      }),
    );
    renderWithQuery(<JoinInvite code="K7M2QX9P" />);

    expect(
      await screen.findByRole("heading", { name: "Ana Lima invited you to be a couple" }),
    ).toBeInTheDocument();
    expect(mocks.get).toHaveBeenCalledWith("/api/invites/{code}", {
      params: { path: { code: "K7M2QX9P" } },
    });
    expect(screen.getByText("Your solo visits stay private.")).toBeInTheDocument();

    await userEvent.click(screen.getByRole("button", { name: "Join Ana Lima" }));

    expect(mocks.post).toHaveBeenCalledWith("/api/couple/join", { body: { code: "K7M2QX9P" } });
    expect(
      await screen.findByRole("heading", { name: "You and Ana Lima are a couple now" }),
    ).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Go to our map" })).toHaveAttribute("href", "/");
  });

  it("asks to leave the current couple first", async () => {
    mocks.get.mockResolvedValue(problem(409, "already_in_couple"));
    renderWithQuery(<JoinInvite code="K7M2QX9P" />);

    expect(
      await screen.findByRole("heading", { name: "Leave your current couple first" }),
    ).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Go to Us" })).toHaveAttribute("href", "/us");
    expect(screen.queryByRole("button", { name: /join/i })).not.toBeInTheDocument();
  });

  it.each([
    ["invite_expired", 410, /has expired/],
    ["invite_not_found", 404, /couldn't find that invite/],
    ["couple_full", 409, /already has two people/],
  ])("explains %s", async (code, status, message) => {
    mocks.get.mockResolvedValue(problem(status, code));
    renderWithQuery(<JoinInvite code="K7M2QX9P" />);

    expect(await screen.findByRole("alert")).toHaveTextContent(message);
    expect(screen.getByRole("link", { name: "Enter a different code" })).toHaveAttribute("href", "/join");
  });

  it("recognizes our own invite", async () => {
    mocks.get.mockResolvedValue(problem(409, "already_in_this_couple"));
    renderWithQuery(<JoinInvite code="K7M2QX9P" />);

    expect(await screen.findByRole("heading", { name: "This is our invite" })).toBeInTheDocument();
  });

  it("shows a join failure without leaving the page", async () => {
    mocks.get.mockResolvedValue(ok(preview));
    mocks.post.mockResolvedValue(problem(409, "couple_full"));
    renderWithQuery(<JoinInvite code="K7M2QX9P" />);

    await userEvent.click(await screen.findByRole("button", { name: "Join Ana Lima" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("already has two people");
    expect(screen.getByRole("button", { name: "Join Ana Lima" })).toBeEnabled();
  });
});
