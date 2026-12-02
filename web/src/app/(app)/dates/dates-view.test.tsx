import { screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ok, problem, renderWithQuery } from "@/test/query";
import { DatesView } from "./dates-view";

const mocks = vi.hoisted(() => ({ get: vi.fn(), post: vi.fn() }));
vi.mock("@/lib/api/client", () => ({ api: { GET: mocks.get, POST: mocks.post } }));

const cafe = { id: "p1", provider: "osm", providerId: "N1", name: "Menta Café", lat: 0, lon: 0, category: "CAFE" };
const park = { id: "p2", provider: "osm", providerId: "W2", name: "Ibirapuera", lat: 0, lon: 0, category: "PARK" };

function aDate(overrides: Record<string, unknown>) {
  return {
    id: "d",
    title: "Date",
    startsAt: "2026-12-04T22:00:00Z",
    status: "PLANNED",
    travelMode: "WALK",
    shared: true,
    awaitingConfirmation: false,
    stops: [cafe, park].map((place, position) => ({ position, place })),
    notes: [],
    createdAt: "2026-11-01T00:00:00Z",
    updatedAt: "2026-11-01T00:00:00Z",
    ...overrides,
  };
}

describe("DatesView", () => {
  beforeEach(() => {
    mocks.get.mockReset();
    mocks.post.mockReset();
  });

  it("invites us to plan the first date", async () => {
    mocks.get.mockResolvedValue(ok({ dates: [] }));
    renderWithQuery(<DatesView />);

    expect(await screen.findByRole("heading", { name: "No dates yet" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Plan our first date" })).toHaveAttribute("href", "/dates/new");
  });

  it("lists upcoming and past dates with their stops", async () => {
    const future = new Date(Date.now() + 7 * 86_400_000).toISOString();
    mocks.get.mockResolvedValue(
      ok({
        dates: [
          aDate({ id: "d1", title: "Friday night", startsAt: future }),
          aDate({ id: "d2", title: "Museum day", startsAt: "2026-01-10T15:00:00Z", status: "DONE" }),
          aDate({ id: "d3", title: "Just me", startsAt: future, shared: false }),
        ],
      }),
    );
    renderWithQuery(<DatesView />);

    const upcoming = (await screen.findByRole("heading", { name: "Coming up" })).closest("section")!;
    expect(within(upcoming).getByRole("link", { name: "Friday night" })).toHaveAttribute("href", "/dates/view?id=d1");
    expect(within(upcoming).getAllByText("Menta Café → Ibirapuera")).toHaveLength(2);
    expect(within(upcoming).getByText("Just mine")).toBeInTheDocument();
    const past = screen.getByRole("heading", { name: "Our past dates" }).closest("section")!;
    expect(within(past).getByRole("link", { name: "Museum day" })).toBeInTheDocument();
    expect(within(past).getByText("We went")).toBeInTheDocument();
  });

  it("asks about past planned dates; confirming moves them to our past dates", async () => {
    const asked = aDate({ id: "d4", title: "Picnic", startsAt: "2026-11-28T15:00:00Z", awaitingConfirmation: true });
    mocks.get
      .mockResolvedValueOnce(ok({ dates: [asked] }))
      .mockResolvedValue(ok({ dates: [{ ...asked, status: "DONE", awaitingConfirmation: false }] }));
    mocks.post.mockResolvedValue(ok({ ...asked, status: "DONE", awaitingConfirmation: false }));
    renderWithQuery(<DatesView />);

    const section = (await screen.findByRole("heading", { name: "Did this happen?", level: 2 })).closest("section")!;
    expect(within(section).getByRole("link", { name: "Picnic" })).toBeInTheDocument();
    await userEvent.click(within(section).getByRole("button", { name: "Yes, we went" }));

    expect(mocks.post).toHaveBeenCalledWith("/api/dates/{id}/confirm", expect.anything());
    expect(await screen.findByText(/Lovely!/)).toBeInTheDocument();
    const past = (await screen.findByRole("heading", { name: "Our past dates" })).closest("section")!;
    expect(within(past).getByRole("link", { name: "Picnic" })).toBeInTheDocument();
    expect(screen.queryByRole("heading", { name: "Did this happen?", level: 2 })).not.toBeInTheDocument();
  });

  it("shows a friendly error", async () => {
    mocks.get.mockResolvedValue(problem(500, "boom"));
    renderWithQuery(<DatesView />);

    expect(await screen.findByRole("alert")).toHaveTextContent("Something went wrong. Please try again.");
    expect(screen.getByRole("button", { name: "Try again" })).toBeInTheDocument();
  });
});
