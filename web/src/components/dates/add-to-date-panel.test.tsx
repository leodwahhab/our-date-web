import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { AddToDateAction } from "@/components/map/place-actions";
import { ok, problem, renderWithQuery } from "@/test/query";

const mocks = vi.hoisted(() => ({ get: vi.fn(), post: vi.fn(), push: vi.fn() }));
vi.mock("@/lib/api/client", () => ({ api: { GET: mocks.get, POST: mocks.post } }));
vi.mock("next/navigation", () => ({ useRouter: () => ({ push: mocks.push }) }));

const poi = { provider: "osm", providerId: "N1", name: "Menta Café", lat: -23.56, lon: -46.65, category: "CAFE" as const };
const place = { id: "p1", ...poi };
const park = { id: "p2", provider: "osm", providerId: "W2", name: "Ibirapuera", lat: -23.58, lon: -46.65, category: "PARK" as const };

function date(id: string, title: string, status: "PLANNED" | "DONE", stops: (typeof place | typeof park)[] = [park]) {
  return {
    id,
    title,
    startsAt: "2026-12-04T22:00:00Z",
    status,
    travelMode: "WALK",
    shared: true,
    awaitingConfirmation: false,
    stops: stops.map((p, position) => ({ position, place: p })),
    notes: [],
    createdAt: "2026-12-01T00:00:00Z",
    updatedAt: "2026-12-01T00:00:00Z",
  };
}

describe("AddToDateAction", () => {
  const ensurePlaceId = vi.fn();

  beforeEach(() => {
    mocks.get.mockReset();
    mocks.post.mockReset();
    mocks.push.mockReset();
    ensurePlaceId.mockReset().mockResolvedValue("p1");
    mocks.get.mockImplementation((path: string) => {
      if (path === "/api/dates")
        return Promise.resolve(ok({ dates: [date("d1", "Friday night", "PLANNED"), date("d0", "Last week", "DONE")] }));
      if (path === "/api/routes/modes") return Promise.resolve(ok({ modes: ["WALK", "DRIVE"] }));
      return Promise.resolve(ok({}));
    });
  });

  function renderAction() {
    return renderWithQuery(
      <div className="grid">
        <AddToDateAction place={poi} placeId={null} ensurePlaceId={ensurePlaceId} />
      </div>,
    );
  }

  it("does nothing until opened", () => {
    renderAction();
    expect(screen.getByRole("button", { name: "Add to a date" })).toHaveAttribute("aria-expanded", "false");
    expect(mocks.get).not.toHaveBeenCalled();
  });

  it("adds the place as the last stop of a planned date", async () => {
    mocks.post.mockResolvedValue(ok(date("d1", "Friday night", "PLANNED", [park, place])));
    renderAction();

    await userEvent.click(screen.getByRole("button", { name: "Add to a date" }));
    expect(screen.getByRole("button", { name: "Add to a date" })).toHaveAttribute("aria-expanded", "true");
    await userEvent.click(await screen.findByRole("button", { name: /Friday night/ }));
    // Only planned dates are offered.
    expect(screen.queryByRole("button", { name: /Last week/ })).not.toBeInTheDocument();

    expect(ensurePlaceId).toHaveBeenCalled();
    expect(mocks.post).toHaveBeenCalledWith("/api/dates/{id}/stops", {
      params: { path: { id: "d1" } },
      body: { placeId: "p1" },
    });
    expect(await screen.findByText(/Added to Friday night\./)).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Open our date" })).toHaveAttribute("href", "/dates/view?id=d1");
  });

  it("starts a new date with this place and opens the editor", async () => {
    mocks.post.mockResolvedValue(ok(date("d9", "Menta Café", "PLANNED", [place]), 201));
    renderAction();

    await userEvent.click(screen.getByRole("button", { name: "Add to a date" }));
    await screen.findByRole("button", { name: /Friday night/ });
    await userEvent.click(screen.getByRole("button", { name: "Start a new date here" }));

    await vi.waitFor(() => expect(mocks.push).toHaveBeenCalledWith("/dates/view?id=d9"));
    const [path, init] = mocks.post.mock.calls[0];
    expect(path).toBe("/api/dates");
    expect(init.body).toMatchObject({ title: "Menta Café", travelMode: "WALK", stopPlaceIds: ["p1"] });
  });

  it("explains a failure", async () => {
    mocks.post.mockResolvedValue(problem(409, "too_many_stops"));
    renderAction();

    await userEvent.click(screen.getByRole("button", { name: "Add to a date" }));
    await userEvent.click(await screen.findByRole("button", { name: /Friday night/ }));

    expect(await screen.findByRole("alert")).toHaveTextContent("A date can have up to 25 stops.");
  });
});
