import { render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import Home from "./page";

vi.mock("./map-home", () => ({ MapHome: () => <p>our map</p> }));

describe("Home", () => {
  it("is the map", () => {
    render(<Home />);
    expect(screen.getByText("our map")).toBeInTheDocument();
  });
});
