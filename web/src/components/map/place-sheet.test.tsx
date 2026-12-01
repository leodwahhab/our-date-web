import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ok, problem, renderWithQuery } from "@/test/query";
import { PlaceSheetContent } from "./place-sheet";

const mocks = vi.hoisted(() => ({ get: vi.fn(), post: vi.fn(), put: vi.fn() }));
vi.mock("@/lib/api/client", () => ({ api: { GET: mocks.get, POST: mocks.post, PUT: mocks.put } }));

const poi = {
  provider: "osm",
  providerId: "N4940939102",
  name: "Menta Café",
  lat: -23.5632,
  lon: -46.6561,
  category: "CAFE" as const,
  address: "Alameda Santos, 1490",
};
const place = { id: "p1", ...poi };
const noFlags = { favorite: false, wantToGo: false };

describe("PlaceSheetContent", () => {
  beforeEach(() => {
    mocks.get.mockReset();
    mocks.post.mockReset();
    mocks.put.mockReset();
  });

  it("shows a new place without creating it", () => {
    renderWithQuery(<PlaceSheetContent selection={{ place: poi, placeId: null }} onPlaceId={() => {}} />);

    expect(screen.getByRole("heading", { name: "Menta Café" })).toBeInTheDocument();
    expect(screen.getByText("Cafe · Alameda Santos, 1490")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Favorite" })).toHaveAttribute("aria-pressed", "false");
    expect(screen.getByRole("button", { name: /I've been here/ })).toHaveAttribute("aria-expanded", "false");
    expect(screen.getByRole("button", { name: /Add to a date/ })).toHaveAttribute("aria-expanded", "false");
    expect(mocks.post).not.toHaveBeenCalled();
    expect(mocks.get).not.toHaveBeenCalled();
  });

  it("creates the place on the first favorite, then sets the flag", async () => {
    mocks.post.mockResolvedValue(ok(place));
    mocks.put.mockResolvedValue(ok({ place, mine: { favorite: true, wantToGo: false } }));
    const onPlaceId = vi.fn();
    renderWithQuery(<PlaceSheetContent selection={{ place: poi, placeId: null }} onPlaceId={onPlaceId} />);

    await userEvent.click(screen.getByRole("button", { name: "Favorite" }));

    await vi.waitFor(() =>
      expect(mocks.put).toHaveBeenCalledWith("/api/places/{id}/flags", {
        params: { path: { id: "p1" } },
        body: { favorite: true },
      }),
    );
    expect(mocks.post).toHaveBeenCalledWith("/api/places", { body: poi });
    expect(onPlaceId).toHaveBeenCalledWith("p1");
  });

  it("shows my flags and my partner's", async () => {
    mocks.get.mockResolvedValue(
      ok({
        place,
        mine: { favorite: false, wantToGo: true },
        partner: { partner: { id: "b", displayName: "Bruno Souza" }, favorite: true, wantToGo: false },
      }),
    );
    renderWithQuery(<PlaceSheetContent selection={{ place: poi, placeId: "p1" }} onPlaceId={() => {}} />);

    expect(await screen.findByText("Bruno Souza loves this")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Want to go" })).toHaveAttribute("aria-pressed", "true");
    expect(screen.getByRole("button", { name: "Favorite" })).toHaveAttribute("aria-pressed", "false");
  });

  it("turns a flag off for a known place without creating it again", async () => {
    mocks.get.mockResolvedValue(ok({ place, mine: { favorite: true, wantToGo: false } }));
    mocks.put.mockResolvedValue(ok({ place, mine: noFlags }));
    renderWithQuery(<PlaceSheetContent selection={{ place: poi, placeId: "p1" }} onPlaceId={() => {}} />);

    const favorite = await screen.findByRole("button", { name: "Favorite", pressed: true });
    await userEvent.click(favorite);

    await vi.waitFor(() =>
      expect(mocks.put).toHaveBeenCalledWith("/api/places/{id}/flags", {
        params: { path: { id: "p1" } },
        body: { favorite: false },
      }),
    );
    expect(mocks.post).not.toHaveBeenCalled();
  });

  it("explains failures", async () => {
    mocks.post.mockResolvedValue(problem(503, "places_unavailable"));
    renderWithQuery(<PlaceSheetContent selection={{ place: poi, placeId: null }} onPlaceId={() => {}} />);

    await userEvent.click(screen.getByRole("button", { name: "Want to go" }));

    expect(await screen.findByRole("alert")).toHaveTextContent(/taking a breather/);
  });
});

describe("PlaceSheetContent visits", () => {
  const bruno = { id: "b", displayName: "Bruno", joinedAt: "2026-01-01T00:00:00Z" };
  const visit = {
    id: "v1",
    place,
    visitedOn: "2024-03",
    withPartner: true,
    joint: true,
    mine: true,
    owner: { id: "a", displayName: "Ana" },
    rating: 4,
    note: "Our first coffee",
    createdAt: "2026-12-01T00:00:00Z",
    updatedAt: "2026-12-01T00:00:00Z",
  };

  function serve(visits: unknown[]) {
    mocks.get.mockImplementation((path: string) => {
      if (path === "/api/couple")
        return Promise.resolve(ok({ id: "c1", createdAt: "2026-01-01T00:00:00Z", partner: bruno }));
      if (path === "/api/visits") return Promise.resolve(ok({ visits }));
      return Promise.resolve(ok({ place, mine: noFlags }));
    });
  }

  beforeEach(() => {
    mocks.get.mockReset();
    mocks.post.mockReset();
    mocks.put.mockReset();
  });

  it("logs a visit together, creating the place first", async () => {
    serve([]);
    mocks.post.mockImplementation((path: string) =>
      Promise.resolve(path === "/api/places" ? ok(place) : ok(visit, 201)),
    );
    const onPlaceId = vi.fn();
    renderWithQuery(<PlaceSheetContent selection={{ place: poi, placeId: null }} onPlaceId={onPlaceId} />);

    const beenHere = screen.getByRole("button", { name: /I've been here/ });
    await userEvent.click(beenHere);
    expect(beenHere).toHaveAttribute("aria-expanded", "true");
    const form = screen.getByRole("form", { name: "Log a visit" });
    expect(beenHere).toHaveAttribute("aria-controls", form.id);

    await userEvent.click(screen.getByRole("radio", { name: "A month" }));
    await userEvent.selectOptions(screen.getByLabelText("Month"), "March");
    await userEvent.clear(screen.getByLabelText("Year"));
    await userEvent.type(screen.getByLabelText("Year"), "2024");
    await userEvent.click(await screen.findByRole("switch", { name: "With Bruno" }));
    expect(screen.getByText("Bruno can see this note too.")).toBeInTheDocument();
    await userEvent.click(screen.getByRole("radio", { name: "4 stars" }));
    await userEvent.type(screen.getByLabelText(/Note/), "Our first coffee");
    await userEvent.click(screen.getByRole("button", { name: "Save visit" }));

    await vi.waitFor(() =>
      expect(mocks.post).toHaveBeenCalledWith("/api/visits", {
        body: { placeId: "p1", visitedOn: "2024-03", withPartner: true, rating: 4, note: "Our first coffee" },
      }),
    );
    expect(mocks.post).toHaveBeenNthCalledWith(1, "/api/places", { body: poi });
    expect(onPlaceId).toHaveBeenCalledWith("p1");
    await vi.waitFor(() => expect(screen.queryByRole("form", { name: "Log a visit" })).not.toBeInTheDocument());
    expect(screen.getByRole("status")).toHaveTextContent("Saved! It's on our map now.");
  });

  it("shows our visit history for a known place and edits my visit", async () => {
    const partners = {
      ...visit,
      id: "v2",
      mine: false,
      owner: { id: "b", displayName: "Bruno" },
      rating: 5,
      note: "Best pastel",
    };
    serve([visit, partners]);
    mocks.put.mockResolvedValue(ok({ ...visit, rating: 2 }));
    renderWithQuery(<PlaceSheetContent selection={{ place: poi, placeId: "p1" }} onPlaceId={() => {}} />);

    const history = await screen.findByRole("list", { name: "Our visits here" });
    expect(history).toHaveTextContent("Our first coffee");
    expect(history).toHaveTextContent("Best pastel");
    expect(mocks.get).toHaveBeenCalledWith("/api/visits", { params: { query: { placeId: "p1" } } });
    // Only my own visit can be changed.
    expect(screen.getAllByRole("button", { name: /Edit visit/ })).toHaveLength(1);

    await userEvent.click(screen.getByRole("button", { name: "Edit visit from March 2024" }));
    const form = screen.getByRole("form", { name: "Edit visit" });
    expect(screen.getByRole("radio", { name: "A month" })).toBeChecked();
    expect(screen.getByRole("radio", { name: "4 stars" })).toBeChecked();
    await userEvent.click(screen.getByRole("radio", { name: "2 stars" }));
    await userEvent.click(screen.getByRole("button", { name: "Save changes" }));

    await vi.waitFor(() =>
      expect(mocks.put).toHaveBeenCalledWith("/api/visits/{id}", {
        params: { path: { id: "v1" } },
        body: { visitedOn: "2024-03", withPartner: true, rating: 2, note: "Our first coffee" },
      }),
    );
    await vi.waitFor(() => expect(form).not.toBeInTheDocument());
  });
});
