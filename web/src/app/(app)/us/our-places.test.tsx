import { screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import type { MapMarkers } from "@/lib/places";
import { ok, problem, renderWithQuery } from "@/test/query";
import { OurPlaces } from "./our-places";

const mocks = vi.hoisted(() => ({ get: vi.fn() }));
vi.mock("@/lib/api/client", () => ({ api: { GET: mocks.get } }));

const place = (id: string, name: string) => ({
  id,
  provider: "osm",
  providerId: `N${id}`,
  name,
  lat: 0,
  lon: 0,
  category: "CAFE" as const,
  address: "Rua A, 1",
});
const flags = (favorite: boolean, wantToGo: boolean) => ({ favorite, wantToGo });

const markers: MapMarkers = {
  partner: { id: "b", displayName: "Bruno" },
  places: [
    { place: place("1", "Menta Café"), mine: flags(true, false), partner: flags(true, false) },
    { place: place("2", "Parque"), mine: flags(false, false), partner: flags(false, true) },
    { place: place("3", "Bar Brahma"), mine: flags(false, true), partner: flags(false, false) },
  ],
};

describe("OurPlaces", () => {
  beforeEach(() => mocks.get.mockReset());

  it("lists favorites and want-to-go places with who saved them", async () => {
    mocks.get.mockResolvedValue(ok(markers));
    renderWithQuery(<OurPlaces />);

    const favorites = await screen.findByRole("list", { name: /Favorites/ });
    expect(within(favorites).getByText("Menta Café")).toBeInTheDocument();
    expect(within(favorites).getByText("Both of us")).toBeInTheDocument();

    const wantToGo = screen.getByRole("list", { name: /Want to go/ });
    const items = within(wantToGo).getAllByRole("listitem");
    expect(items.map((li) => li.textContent)).toEqual([
      expect.stringContaining("Parque"),
      expect.stringContaining("Bar Brahma"),
    ]);
    expect(items[0]).toHaveTextContent("Bruno");
    expect(items[1]).toHaveTextContent("You");
    expect(mocks.get).toHaveBeenCalledWith("/api/markers");
  });

  it("points to the map when there's nothing yet", async () => {
    mocks.get.mockResolvedValue(ok({ places: [] }));
    renderWithQuery(<OurPlaces />);
    expect(await screen.findByText("No places yet")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Open our map" })).toHaveAttribute("href", "/");
  });

  it("shows loading, then an error with a retry", async () => {
    mocks.get.mockResolvedValueOnce(problem(500, "internal"));
    mocks.get.mockResolvedValueOnce(ok(markers));
    renderWithQuery(<OurPlaces />);
    expect(screen.getByRole("status", { name: "Loading our places" })).toBeInTheDocument();

    expect(await screen.findByRole("alert")).toHaveTextContent("couldn't load our places");
    await userEvent.click(screen.getByRole("button", { name: "Try again" }));
    expect(await screen.findByText("Menta Café")).toBeInTheDocument();
  });
});
