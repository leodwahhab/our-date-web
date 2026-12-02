import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import type { Couple } from "@/lib/couple";
import { ok, problem, renderWithQuery } from "@/test/query";
import { UsView } from "./us-view";

const mocks = vi.hoisted(() => ({ get: vi.fn(), post: vi.fn() }));

vi.mock("@/lib/api/client", () => ({ api: { GET: mocks.get, POST: mocks.post } }));

const soloCouple: Couple = {
  id: "c1",
  createdAt: "2026-12-01T10:00:00Z",
  invite: { code: "K7M2QX9P", expiresAt: "2026-12-08T10:00:00Z", expired: false },
};

const fullCouple: Couple = {
  id: "c1",
  createdAt: "2026-12-01T10:00:00Z",
  partner: {
    id: "b",
    displayName: "Bruno Souza",
    avatarUrl: undefined,
    joinedAt: "2026-12-02T10:00:00Z",
  },
};

describe("UsView", () => {
  beforeEach(() => {
    mocks.get.mockReset();
    mocks.post.mockReset();
  });

  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it("offers to create a couple when solo", async () => {
    mocks.get.mockResolvedValue(problem(404, "not_in_couple"));
    mocks.post.mockResolvedValue(ok(soloCouple, 201));
    renderWithQuery(<UsView />);

    expect(await screen.findByText("It's just you for now")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "I have an invite code" })).toHaveAttribute("href", "/join");

    await userEvent.click(screen.getByRole("button", { name: "Create our couple" }));

    expect(mocks.post).toHaveBeenCalledWith("/api/couple");
    expect(await screen.findByLabelText("Invite code")).toHaveTextContent("K7M2-QX9P");
    expect(screen.getByText("Waiting for your partner")).toBeInTheDocument();
  });

  it("shows the invite link and copies it", async () => {
    const writeText = vi.fn().mockResolvedValue(undefined);
    vi.stubGlobal("navigator", { ...navigator, clipboard: { writeText }, share: undefined });
    mocks.get.mockResolvedValue(ok(soloCouple));
    renderWithQuery(<UsView />);

    expect(await screen.findByText(`${window.location.origin}/join?code=K7M2QX9P`)).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Share invite" })).not.toBeInTheDocument();

    await userEvent.click(screen.getByRole("button", { name: "Copy link" }));
    expect(writeText).toHaveBeenCalledWith(`${window.location.origin}/join?code=K7M2QX9P`);
    expect(await screen.findByText("Link copied.")).toBeInTheDocument();

    await userEvent.click(screen.getByRole("button", { name: "Copy code" }));
    expect(writeText).toHaveBeenLastCalledWith("K7M2QX9P");
  });

  it("shares with the Web Share API when available", async () => {
    const share = vi.fn().mockResolvedValue(undefined);
    vi.stubGlobal("navigator", { ...navigator, share });
    mocks.get.mockResolvedValue(ok(soloCouple));
    renderWithQuery(<UsView />);

    await userEvent.click(await screen.findByRole("button", { name: "Share invite" }));

    expect(share).toHaveBeenCalledWith(
      expect.objectContaining({ url: `${window.location.origin}/join?code=K7M2QX9P` }),
    );
  });

  it("regenerates the code", async () => {
    mocks.get.mockResolvedValue(ok(soloCouple));
    mocks.post.mockResolvedValue(
      ok({ ...soloCouple, invite: { code: "NEWCODE2", expiresAt: "2026-12-09T10:00:00Z", expired: false } }),
    );
    renderWithQuery(<UsView />);

    await userEvent.click(await screen.findByRole("button", { name: "Make a new code" }));

    expect(mocks.post).toHaveBeenCalledWith("/api/couple/invite");
    expect(await screen.findByLabelText("Invite code")).toHaveTextContent("NEWC-ODE2");
    expect(screen.getByText(/the old one no longer works/i)).toBeInTheDocument();
  });

  it("asks for a new code when the invite expired", async () => {
    mocks.get.mockResolvedValue(
      ok({ ...soloCouple, invite: { ...soloCouple.invite!, expired: true } }),
    );
    renderWithQuery(<UsView />);

    expect(await screen.findByText(/this invite expired/i)).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Copy link" })).not.toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Make a new code" })).toBeInTheDocument();
  });

  it("shows the partner once they joined", async () => {
    mocks.get.mockResolvedValue(ok(fullCouple));
    renderWithQuery(<UsView />);

    expect(await screen.findByRole("heading", { name: "Bruno Souza" })).toBeInTheDocument();
    expect(screen.getByRole("img", { name: "Bruno Souza" })).toHaveTextContent("BS");
    expect(screen.queryByText("Invite your partner")).not.toBeInTheDocument();
  });

  it("explains a failed load", async () => {
    mocks.get.mockResolvedValue({ response: new Response(null, { status: 500 }) });
    renderWithQuery(<UsView />);

    expect(await screen.findByRole("alert")).toHaveTextContent("couldn't load your couple");
  });
});
