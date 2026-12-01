import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { localDay } from "@/lib/dates";
import { ok, problem, renderWithQuery } from "@/test/query";
import { ConfirmPrompt } from "./confirm-prompt";

const mocks = vi.hoisted(() => ({ post: vi.fn() }));
vi.mock("@/lib/api/client", () => ({ api: { POST: mocks.post } }));

const cafe = { id: "p1", provider: "osm", providerId: "N1", name: "Menta Café", lat: 0, lon: 0, category: "CAFE" as const };
const park = { id: "p2", provider: "osm", providerId: "W2", name: "Ibirapuera", lat: 0, lon: 0, category: "PARK" as const };
const date = {
  id: "d1",
  startsAt: "2026-11-28T22:30:00Z",
  shared: true,
  stops: [cafe, park].map((place, position) => ({ position, place })),
};

describe("ConfirmPrompt", () => {
  beforeEach(() => mocks.post.mockReset());

  it("asks whether it happened and explains what confirming does", () => {
    renderWithQuery(<ConfirmPrompt date={date} />);

    expect(screen.getByRole("heading", { name: "Did this happen?" })).toBeInTheDocument();
    expect(screen.getByText("If we went, we'll log a visit at each stop for both of us.")).toBeInTheDocument();
    // Nothing is confirmed until one of us answers.
    expect(mocks.post).not.toHaveBeenCalled();
  });

  it("confirms with the date's local day and refreshes visits, dates and markers", async () => {
    mocks.post.mockResolvedValue(ok({ id: "d1", status: "DONE" }));
    const onAnswered = vi.fn();
    const { client } = renderWithQuery(<ConfirmPrompt date={date} onAnswered={onAnswered} />);
    const invalidate = vi.spyOn(client, "invalidateQueries");

    await userEvent.click(screen.getByRole("button", { name: "Yes, we went" }));

    expect(mocks.post).toHaveBeenCalledWith("/api/dates/{id}/confirm", {
      params: { path: { id: "d1" } },
      body: { visitedOn: localDay(date.startsAt) },
    });
    await vi.waitFor(() => expect(onAnswered).toHaveBeenCalledWith(expect.stringContaining("places we've been")));
    const keys = invalidate.mock.calls.map(([filters]) => filters?.queryKey);
    expect(keys).toEqual(expect.arrayContaining([["dates"], ["visits"], ["markers"]]));
  });

  it("cancels without logging anything", async () => {
    mocks.post.mockResolvedValue(ok({ id: "d1", status: "CANCELLED" }));
    const onAnswered = vi.fn();
    renderWithQuery(<ConfirmPrompt date={{ ...date, shared: false }} onAnswered={onAnswered} />);

    expect(screen.getByText("If you went, we'll log a visit at each stop for you.")).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "No, it didn't happen" }));

    expect(mocks.post).toHaveBeenCalledTimes(1);
    expect(mocks.post).toHaveBeenCalledWith("/api/dates/{id}/cancel", { params: { path: { id: "d1" } } });
    await vi.waitFor(() => expect(onAnswered).toHaveBeenCalledWith(expect.stringContaining("Nothing was logged")));
  });

  it("explains why it can't be confirmed", async () => {
    mocks.post.mockResolvedValue(problem(409, "date_cancelled"));
    renderWithQuery(<ConfirmPrompt date={date} />);

    await userEvent.click(screen.getByRole("button", { name: "Yes, we went" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("This date was cancelled.");
  });
});
