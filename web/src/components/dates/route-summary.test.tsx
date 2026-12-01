import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { problem } from "@/test/query";
import { ApiError } from "@/lib/api/errors";
import { RouteSummary, formatDistance, formatDuration } from "./route-summary";

const cafe = { lat: -23.56, lon: -46.65 };
const park = { lat: -23.58, lon: -46.66 };
const idle = { isFetching: false, isError: false, error: null };

describe("RouteSummary", () => {
  it("formats distances and durations", () => {
    expect(formatDistance(843)).toBe("840 m");
    expect(formatDistance(2400)).toBe("2.4 km");
    expect(formatDistance(23_400)).toBe("23 km");
    expect(formatDuration(30)).toBe("1 min");
    expect(formatDuration(1800)).toBe("30 min");
    expect(formatDuration(3900)).toBe("1 h 5 min");
    expect(formatDuration(7200)).toBe("2 h");
  });

  it("shows nothing without stops", () => {
    const { container } = render(<RouteSummary stops={[]} mode="WALK" route={idle} />);
    expect(container).toBeEmptyDOMElement();
  });

  it("asks for a second stop, but already links one stop to Google Maps", () => {
    render(<RouteSummary stops={[cafe]} mode="DRIVE" route={idle} />);
    expect(screen.getByRole("status")).toHaveTextContent("Add another stop to see our route.");
    expect(screen.getByRole("link", { name: /^Open in Google Maps/ })).toHaveAttribute(
      "href",
      "https://www.google.com/maps/dir/?api=1&destination=-23.56%2C-46.65&travelmode=driving",
    );
  });

  it("explains a route the provider can't find", () => {
    const body = problem(422, "route_not_found").error;
    render(
      <RouteSummary stops={[cafe, park]} mode="WALK" route={{ ...idle, isError: true, error: new ApiError(422, body) }} />,
    );
    expect(screen.getByRole("status")).toHaveTextContent("We couldn't find a route between these places.");
  });
});
