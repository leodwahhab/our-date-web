import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import type { MapViewProps } from "@/components/map/map-view";
import { ok, problem, renderWithQuery } from "@/test/query";
import { DateScreen } from "./date-screen";

const mocks = vi.hoisted(() => ({
  get: vi.fn(),
  post: vi.fn(),
  put: vi.fn(),
  del: vi.fn(),
  push: vi.fn(),
  replace: vi.fn(),
  props: null as null | MapViewProps,
}));
vi.mock("@/lib/api/client", () => ({ api: { GET: mocks.get, POST: mocks.post, PUT: mocks.put, DELETE: mocks.del } }));
vi.mock("next/navigation", () => ({ useRouter: () => ({ push: mocks.push, replace: mocks.replace }) }));
vi.mock("next/dynamic", () => ({
  default: () =>
    function MapViewStub(props: MapViewProps) {
      mocks.props = props;
      return <div data-testid="map" />;
    },
}));

const cafe = { id: "p1", provider: "osm", providerId: "N1", name: "Menta Café", lat: -23.56, lon: -46.65, category: "CAFE" };
const park = { id: "p2", provider: "osm", providerId: "W2", name: "Ibirapuera", lat: -23.58, lon: -46.66, category: "PARK" };

const saved = {
  id: "d1",
  title: "Friday night",
  startsAt: "2026-12-04T22:00:00Z",
  status: "PLANNED",
  travelMode: "WALK",
  shared: true,
  awaitingConfirmation: false,
  stops: [cafe, park].map((place, position) => ({ position, place })),
  notes: [
    { author: { id: "a", displayName: "Ana" }, mine: true, body: "Bring a jacket", updatedAt: "x" },
    { author: { id: "b", displayName: "Bruno" }, mine: false, body: "I'll book", updatedAt: "x" },
  ],
  createdAt: "2026-11-01T00:00:00Z",
  updatedAt: "2026-11-01T00:00:00Z",
};

describe("DateScreen", () => {
  beforeEach(() => {
    Object.values(mocks).forEach((m) => typeof m === "function" && m.mockReset());
    mocks.props = null;
    mocks.get.mockImplementation((path: string) => {
      if (path === "/api/dates/{id}") return Promise.resolve(ok(saved));
      if (path === "/api/routes/modes") return Promise.resolve(ok({ modes: ["WALK", "DRIVE"] }));
      return Promise.resolve(ok({}));
    });
  });

  it("opens a date with its stops on the map and saves changes for both of us", async () => {
    mocks.put.mockResolvedValue(ok({ ...saved, title: "Saturday night" }));
    renderWithQuery(<DateScreen dateId="d1" />);

    const title = await screen.findByLabelText("What are we doing?");
    expect(title).toHaveValue("Friday night");
    expect(screen.getByLabelText("My note")).toHaveValue("Bring a jacket");
    expect(screen.getByRole("list", { name: "Notes from my partner" })).toHaveTextContent("I'll book");
    expect(mocks.props?.features.map((f) => [f.name, f.kind])).toEqual([
      ["Menta Café", "planned"],
      ["Ibirapuera", "planned"],
    ]);

    await userEvent.clear(title);
    await userEvent.type(title, "Saturday night");
    await userEvent.click(screen.getByRole("button", { name: "Move Ibirapuera up" }));
    await userEvent.click(screen.getByRole("button", { name: "Save changes" }));

    await vi.waitFor(() => expect(mocks.put).toHaveBeenCalled());
    const [path, init] = mocks.put.mock.calls[0];
    expect(path).toBe("/api/dates/{id}");
    expect(init).toMatchObject({
      params: { path: { id: "d1" } },
      body: {
        title: "Saturday night",
        startsAt: "2026-12-04T22:00:00.000Z",
        travelMode: "WALK",
        stopPlaceIds: ["p2", "p1"],
        note: "Bring a jacket",
      },
    });
    expect(await screen.findByText("Saved. We'll both see the changes.")).toBeInTheDocument();
  });

  it("explains a date we can't open", async () => {
    mocks.get.mockResolvedValue(problem(404, "date_not_found"));
    renderWithQuery(<DateScreen dateId="nope" />);

    expect(await screen.findByRole("alert")).toHaveTextContent("This date isn't here anymore.");
    expect(screen.getByRole("link", { name: "Back to our dates" })).toHaveAttribute("href", "/dates");
  });

  it("starts a new date empty, asking for a first stop", async () => {
    renderWithQuery(<DateScreen dateId={null} />);

    expect(screen.getByRole("heading", { name: "Plan a date", level: 2 })).toBeInTheDocument();
    expect(screen.getByRole("combobox")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Save our date" })).toBeDisabled();
  });
});
