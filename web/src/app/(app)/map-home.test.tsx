import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import type { MapViewProps } from "@/components/map/map-view";
import { ok, renderWithQuery } from "@/test/query";
import { MapHome } from "./map-home";

const mocks = vi.hoisted(() => ({ get: vi.fn(), props: null as null | MapViewProps }));
vi.mock("@/lib/api/client", () => ({ api: { GET: mocks.get } }));
vi.mock("next/navigation", () => ({ useRouter: () => ({ push: vi.fn() }) }));
// The real map needs WebGL: render a stub that exposes its props.
vi.mock("next/dynamic", () => ({
  default: () =>
    function MapViewStub(props: MapViewProps) {
      mocks.props = props;
      return <div data-testid="map" />;
    },
}));

const marked = {
  place: { id: "p1", provider: "osm", providerId: "N1", name: "Menta Café", lat: -23.56, lon: -46.65, category: "CAFE" },
  mine: { favorite: false, wantToGo: false },
  partner: { favorite: true, wantToGo: false },
};

describe("MapHome", () => {
  beforeEach(() => {
    mocks.get.mockReset();
    mocks.props = null;
    mocks.get.mockImplementation((path: string) => {
      if (path === "/api/markers") return Promise.resolve(ok({ places: [marked], partner: { id: "b", displayName: "Bruno" } }));
      if (path === "/api/couple") return Promise.resolve(ok({ id: "c1", createdAt: "2026-12-01T00:00:00Z" }));
      if (path === "/api/places/{id}") return Promise.resolve(ok({ place: marked.place, mine: marked.mine }));
      if (path === "/api/places/pois")
        return Promise.resolve(
          ok({ pois: [{ provider: "osm", providerId: "N9", name: "Bar", lat: -23.55, lon: -46.6, category: "BAR" }], truncated: false }),
        );
      return Promise.resolve(ok({}));
    });
  });

  it("shows our marked places with the partner badge and opens the sheet on a marker", async () => {
    renderWithQuery(<MapHome />);

    await vi.waitFor(() => expect(mocks.props?.features).toHaveLength(1));
    const [feature] = mocks.props!.features;
    expect(feature).toMatchObject({ kind: "favorite", badge: "partner", badgeText: "B" });

    mocks.props!.onSelect!(feature);
    expect(await screen.findByRole("region", { name: "Menta Café" })).toBeInTheDocument();
  });

  it("draws visited places: together beats favorite, my solo visits get their own marker", async () => {
    const park = { id: "p2", provider: "osm", providerId: "N2", name: "Parque", lat: -23.58, lon: -46.66, category: "PARK" };
    const base = { owner: { id: "a", displayName: "Ana" }, createdAt: "2026-12-01T00:00:00Z", updatedAt: "2026-12-01T00:00:00Z" };
    const fallback = mocks.get.getMockImplementation()!;
    mocks.get.mockImplementation((path: string, init?: unknown) =>
      path === "/api/visits"
        ? Promise.resolve(
            ok({
              visits: [
                { ...base, id: "v1", place: marked.place, withPartner: true, joint: true, mine: false },
                { ...base, id: "v2", place: park, withPartner: false, joint: false, mine: true },
              ],
            }),
          )
        : fallback(path, init),
    );
    renderWithQuery(<MapHome />);

    await vi.waitFor(() => expect(mocks.props?.features).toHaveLength(2));
    const kinds = Object.fromEntries(mocks.props!.features.map((f) => [f.name, f.kind]));
    expect(kinds).toEqual({ "Menta Café": "jointVisited", Parque: "soloVisited" });

    // A place known only from visits opens with our id (no need to create it again).
    mocks.props!.onSelect!(mocks.props!.features.find((f) => f.name === "Parque")!);
    expect(await screen.findByRole("region", { name: "Parque" })).toBeInTheDocument();
    await vi.waitFor(() =>
      expect(mocks.get).toHaveBeenCalledWith("/api/visits", { params: { query: { placeId: "p2" } } }),
    );
  });

  it("draws the stops of our planned dates as planned markers (planned beats favorite)", async () => {
    const park = { id: "p2", provider: "osm", providerId: "N2", name: "Parque", lat: -23.58, lon: -46.66, category: "PARK" };
    const stops = [marked.place, park].map((place, position) => ({ position, place }));
    const base = { travelMode: "WALK", shared: true, awaitingConfirmation: false, notes: [], createdAt: "x", updatedAt: "x" };
    const fallback = mocks.get.getMockImplementation()!;
    mocks.get.mockImplementation((path: string, init?: unknown) =>
      path === "/api/dates"
        ? Promise.resolve(
            ok({
              dates: [
                { ...base, id: "d1", title: "Friday", startsAt: "2026-12-04T22:00:00Z", status: "PLANNED", stops },
                { ...base, id: "d2", title: "Old", startsAt: "2026-11-01T22:00:00Z", status: "CANCELLED", stops: [] },
              ],
            }),
          )
        : fallback(path, init),
    );
    renderWithQuery(<MapHome />);

    await vi.waitFor(() => expect(mocks.props?.features).toHaveLength(2));
    const kinds = Object.fromEntries(mocks.props!.features.map((f) => [f.name, f.kind]));
    expect(kinds).toEqual({ "Menta Café": "planned", Parque: "planned" });
  });

  it("loads POIs for the visible area when a chip is on, and hides a layer from the legend", async () => {
    renderWithQuery(<MapHome />);
    await vi.waitFor(() => expect(mocks.props).not.toBeNull());
    mocks.props!.onViewportChange!({
      box: { south: -23.565, west: -46.655, north: -23.545, east: -46.635 },
      center: { lat: -23.555, lon: -46.645 },
      zoom: 15,
    });

    await userEvent.click(screen.getByRole("button", { name: "Bars" }));

    await vi.waitFor(() => expect(mocks.props?.features).toHaveLength(2));
    expect(mocks.get).toHaveBeenCalledWith("/api/places/pois", {
      params: { query: { south: -23.57, west: -46.66, north: -23.54, east: -46.63, category: "BAR", basemap: "OSM" } },
    });

    await userEvent.click(screen.getByRole("button", { name: "Legend and layers" }));
    await userEvent.click(screen.getByRole("checkbox", { name: "Show places" }));
    await vi.waitFor(() => expect(mocks.props?.features.map((f) => f.name)).toEqual(["Menta Café"]));
  });
});
