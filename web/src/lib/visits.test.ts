import { describe, expect, it } from "vitest";
import { formatVisitedOn, visitedOnPrecision } from "./visits";

describe("visit dates", () => {
  it("formats partial dates", () => {
    expect(formatVisitedOn("2024")).toBe("2024");
    expect(formatVisitedOn("2024-03")).toBe("March 2024");
    expect(formatVisitedOn("2024-03-15")).toBe("March 15, 2024");
    expect(formatVisitedOn(undefined)).toBeNull();
  });

  it("reads the precision", () => {
    expect(visitedOnPrecision(undefined)).toBe("none");
    expect(visitedOnPrecision("2024")).toBe("year");
    expect(visitedOnPrecision("2024-03")).toBe("month");
    expect(visitedOnPrecision("2024-03-15")).toBe("day");
  });
});
