import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ok, problem, renderWithQuery } from "@/test/query";
import { SearchPill } from "./search-pill";

const mocks = vi.hoisted(() => ({ get: vi.fn() }));
vi.mock("@/lib/api/client", () => ({ api: { GET: mocks.get } }));

const results = [
  {
    provider: "osm",
    providerId: "W125450993",
    name: "Parque Ibirapuera",
    lat: -23.5877,
    lon: -46.6585,
    category: "PARK",
    address: "Avenida Pedro Álvares Cabral, São Paulo",
  },
  { provider: "osm", providerId: "N1", name: "Ibirapuera Café", lat: -23.58, lon: -46.65, category: "CAFE" },
];

describe("SearchPill", () => {
  beforeEach(() => mocks.get.mockReset());

  it("searches near the visible map and picks a result with the keyboard", async () => {
    mocks.get.mockResolvedValue(ok({ results }));
    const onPick = vi.fn();
    renderWithQuery(<SearchPill near={{ lat: -23.5512, lon: -46.6334 }} onPick={onPick} />);

    const input = screen.getByRole("combobox", { name: "Search places" });
    await userEvent.type(input, "ibira");

    expect(await screen.findByRole("option", { name: /Parque Ibirapuera/ })).toBeInTheDocument();
    expect(mocks.get).toHaveBeenCalledWith("/api/places/search", {
      params: { query: { q: "ibira", lat: -23.55, lon: -46.63 } },
    });
    expect(screen.getByRole("option", { name: /Parque Ibirapuera/ })).toHaveTextContent(
      "Park · Avenida Pedro Álvares Cabral, São Paulo",
    );

    await userEvent.keyboard("{ArrowDown}{ArrowDown}{Enter}");
    expect(onPick).toHaveBeenCalledWith(results[1]);
    expect(screen.queryByRole("listbox")).not.toBeInTheDocument();
  });

  it("waits for two characters", async () => {
    renderWithQuery(<SearchPill near={null} onPick={() => {}} />);
    await userEvent.type(screen.getByRole("combobox"), "a");
    await new Promise((r) => setTimeout(r, 400));
    expect(mocks.get).not.toHaveBeenCalled();
  });

  it("says when nothing was found or the service failed", async () => {
    mocks.get.mockResolvedValueOnce(ok({ results: [] }));
    renderWithQuery(<SearchPill near={null} onPick={() => {}} />);
    await userEvent.type(screen.getByRole("combobox"), "zzzz");
    expect(await screen.findByText(/Nothing found/)).toBeInTheDocument();

    mocks.get.mockResolvedValueOnce(problem(503, "places_unavailable"));
    await userEvent.type(screen.getByRole("combobox"), "x");
    expect(await screen.findByText(/taking a breather/)).toBeInTheDocument();
  });

  it("picks a result with a click", async () => {
    mocks.get.mockResolvedValue(ok({ results }));
    const onPick = vi.fn();
    renderWithQuery(<SearchPill near={null} onPick={onPick} />);
    await userEvent.type(screen.getByRole("combobox"), "parque");
    await userEvent.click(await screen.findByRole("option", { name: /Parque Ibirapuera/ }));
    expect(onPick).toHaveBeenCalledWith(results[0]);
    expect(screen.getByRole("combobox")).toHaveValue("Parque Ibirapuera");
  });
});
