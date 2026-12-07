import { screen } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ok, problem, renderWithQuery } from "@/test/query";
import { PlaceInfoSection } from "./place-info";

const mocks = vi.hoisted(() => ({ get: vi.fn() }));
vi.mock("@/lib/api/client", () => ({ api: { GET: mocks.get } }));

const googlePlace = {
  provider: "google",
  providerId: "ChIJabc",
  name: "Bar B",
  lat: -23.57,
  lon: -46.65,
  category: "BAR" as const,
};

describe("PlaceInfoSection", () => {
  beforeEach(() => mocks.get.mockReset());

  it("looks up and shows the photo with its credit, the rating and Google's attribution", async () => {
    mocks.get.mockResolvedValue(
      ok({
        provider: "google",
        rating: 4.6,
        ratingCount: 1234,
        website: "https://bar.example",
        openingHours: "Monday: Closed; Tuesday: 6:00 PM – 1:00 AM",
        photo: { url: "https://lh3.googleusercontent.com/x", authors: [{ displayName: "Ana", uri: "https://maps.google.com/ana" }] },
      }),
    );

    renderWithQuery(<PlaceInfoSection place={googlePlace} />);

    expect(await screen.findByRole("img", { name: "Photo of Bar B" })).toHaveAttribute(
      "src",
      "https://lh3.googleusercontent.com/x",
    );
    expect(screen.getByRole("link", { name: "Ana" })).toHaveAttribute("href", "https://maps.google.com/ana");
    expect(screen.getByLabelText("Rated 4.6 out of 5 from 1234 reviews")).toBeInTheDocument();
    expect(screen.getByText("Tuesday: 6:00 PM – 1:00 AM")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Website" })).toHaveAttribute("href", "https://bar.example");
    expect(screen.getByText("Place data © Google")).toBeInTheDocument();
    expect(mocks.get).toHaveBeenCalledWith("/api/places/info", {
      params: { query: { provider: "google", providerId: "ChIJabc" } },
    });
  });

  it("never looks up OpenStreetMap places", () => {
    const { container } = renderWithQuery(
      <PlaceInfoSection place={{ ...googlePlace, provider: "osm", providerId: "N1" }} />,
    );

    expect(container).toBeEmptyDOMElement();
    expect(mocks.get).not.toHaveBeenCalled();
  });

  it("shows nothing when the lookup fails", async () => {
    mocks.get.mockResolvedValue(problem(503, "places_unavailable"));

    const { container } = renderWithQuery(<PlaceInfoSection place={googlePlace} />);

    await vi.waitFor(() => expect(container).toBeEmptyDOMElement());
  });
});
