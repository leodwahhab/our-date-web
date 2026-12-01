import { describe, expect, it } from "vitest";
import type { Place } from "./places";
import {
  defaultStart,
  fromLocalInput,
  localDay,
  moveItem,
  plannedDates,
  plannedMarkerInputs,
  splitDates,
  toLocalInput,
  type OurDate,
} from "./dates";

const cafe = { id: "p1", provider: "osm", providerId: "N1", name: "Menta Café", lat: -23.56, lon: -46.65, category: "CAFE" as const };
const park = { id: "p2", provider: "osm", providerId: "W2", name: "Ibirapuera", lat: -23.58, lon: -46.65, category: "PARK" as const };

function date(id: string, startsAt: string, status: OurDate["status"], places: Place[] = [cafe]): OurDate {
  return {
    id,
    title: id,
    startsAt,
    status,
    travelMode: "WALK",
    shared: true,
    awaitingConfirmation: false,
    stops: places.map((place, position) => ({ position, place })),
    notes: [],
    createdAt: "2026-11-01T00:00:00Z",
    updatedAt: "2026-11-01T00:00:00Z",
  };
}

describe("moveItem", () => {
  it("moves an item up and down", () => {
    expect(moveItem(["a", "b", "c"], 2, 0)).toEqual(["c", "a", "b"]);
    expect(moveItem(["a", "b", "c"], 0, 1)).toEqual(["b", "a", "c"]);
  });

  it("ignores moves out of range", () => {
    expect(moveItem(["a", "b"], 0, -1)).toEqual(["a", "b"]);
    expect(moveItem(["a", "b"], 1, 2)).toEqual(["a", "b"]);
  });
});

describe("splitDates", () => {
  const now = new Date("2026-12-01T12:00:00Z");

  it("asks about past planned dates and sorts each section", () => {
    const { toConfirm, upcoming, past } = splitDates(
      [
        date("later", "2026-12-20T20:00:00Z", "PLANNED"),
        date("soon", "2026-12-04T20:00:00Z", "PLANNED"),
        date("ask", "2026-11-28T20:00:00Z", "PLANNED"),
        date("went", "2026-11-01T20:00:00Z", "DONE"),
        date("skipped", "2026-11-10T20:00:00Z", "CANCELLED"),
      ],
      now,
    );
    expect(toConfirm.map((d) => d.id)).toEqual(["ask"]);
    expect(upcoming.map((d) => d.id)).toEqual(["soon", "later"]);
    expect(past.map((d) => d.id)).toEqual(["skipped", "went"]);
  });
});

describe("plannedMarkerInputs", () => {
  it("marks the stops of planned dates only, once per place", () => {
    const inputs = plannedMarkerInputs([
      date("a", "2026-12-04T20:00:00Z", "PLANNED", [cafe, park, cafe]),
      date("b", "2026-11-01T20:00:00Z", "DONE", [park]),
      date("c", "2026-12-05T20:00:00Z", "CANCELLED", [park]),
    ]);
    expect(inputs).toEqual([
      { place: cafe, planned: true },
      { place: park, planned: true },
    ]);
  });

  it("lists planned dates that can take another stop", () => {
    const full = date("full", "2026-12-04T20:00:00Z", "PLANNED", Array.from({ length: 25 }, () => cafe));
    expect(plannedDates([full, date("x", "2026-12-06T20:00:00Z", "PLANNED"), date("y", "2026-12-05T20:00:00Z", "PLANNED")]).map((d) => d.id)).toEqual(["y", "x"]);
  });
});

describe("local date helpers", () => {
  it("round-trips a datetime-local value", () => {
    const iso = fromLocalInput("2026-12-04T19:30")!;
    expect(toLocalInput(iso)).toBe("2026-12-04T19:30");
    expect(localDay(iso)).toBe("2026-12-04");
    expect(fromLocalInput("")).toBeNull();
  });

  it("defaults new dates to tomorrow at 7 pm", () => {
    const start = new Date(defaultStart(new Date(2026, 11, 1, 10, 0)));
    expect(start.getDate()).toBe(2);
    expect(start.getHours()).toBe(19);
  });
});
