import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ok, problem, renderWithQuery } from "@/test/query";
import { UsView } from "./us-view";

const mocks = vi.hoisted(() => ({ get: vi.fn(), post: vi.fn() }));

vi.mock("@/lib/api/client", () => ({ api: { GET: mocks.get, POST: mocks.post } }));

const together = {
  id: "c1",
  createdAt: "2026-12-01T10:00:00Z",
  partner: { id: "b", displayName: "Bruno", joinedAt: "2026-12-02T10:00:00Z" },
};

const waiting = {
  id: "c1",
  createdAt: "2026-12-01T10:00:00Z",
  invite: { code: "K7M2QX9P", expiresAt: "2026-12-08T10:00:00Z", expired: false },
};

async function openLeave() {
  await userEvent.click(await screen.findByRole("button", { name: "Leave our couple" }));
}

describe("Leave our couple", () => {
  beforeEach(() => {
    mocks.get.mockReset();
    mocks.post.mockReset();
  });

  it("explains what happens to whose data before leaving", async () => {
    mocks.get.mockResolvedValue(ok(together));
    renderWithQuery(<UsView />);
    await openLeave();

    expect(screen.getByText(/our couple ends for both of us. bruno goes back/i)).toBeInTheDocument();
    expect(screen.getByText(/you keep your own favorites/i)).toBeInTheDocument();
    expect(screen.getByText(/bruno keeps theirs/i)).toBeInTheDocument();
    expect(screen.getByText(/nothing carries over to a future couple/i)).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Download my data (JSON)" })).toBeInTheDocument();
    expect(mocks.post).not.toHaveBeenCalled();
  });

  it("can be cancelled", async () => {
    mocks.get.mockResolvedValue(ok(together));
    renderWithQuery(<UsView />);
    await openLeave();

    await userEvent.click(screen.getByRole("button", { name: "Cancel" }));

    expect(screen.queryByRole("button", { name: "Yes, leave our couple" })).not.toBeInTheDocument();
    expect(mocks.post).not.toHaveBeenCalled();
  });

  it("leaves after confirmation and shows the solo state", async () => {
    mocks.get.mockResolvedValue(ok(together));
    mocks.post.mockResolvedValue({ response: new Response(null, { status: 204 }) });
    renderWithQuery(<UsView />);
    await openLeave();

    await userEvent.click(screen.getByRole("button", { name: "Yes, leave our couple" }));

    expect(mocks.post).toHaveBeenCalledWith("/api/couple/leave");
    expect(await screen.findByRole("status")).toHaveTextContent("You left the couple");
    expect(screen.getByText("It's just you for now")).toBeInTheDocument();
  });

  it("tells the sole member the invite goes away", async () => {
    mocks.get.mockResolvedValue(ok(waiting));
    renderWithQuery(<UsView />);
    await openLeave();

    expect(screen.getByText(/deletes this couple and its invite code/i)).toBeInTheDocument();
  });

  it("keeps everything when leaving fails", async () => {
    mocks.get.mockResolvedValue(ok(together));
    mocks.post.mockResolvedValue(problem(500, "unexpected"));
    renderWithQuery(<UsView />);
    await openLeave();

    await userEvent.click(screen.getByRole("button", { name: "Yes, leave our couple" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Nothing was changed");
    expect(screen.getByRole("heading", { name: "Bruno" })).toBeInTheDocument();
  });
});
