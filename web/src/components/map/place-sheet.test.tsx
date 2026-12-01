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
    expect(screen.getByRole("button", { name: /I've been here/ })).toBeDisabled();
    expect(screen.getByRole("button", { name: /Add to a date/ })).toBeDisabled();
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
