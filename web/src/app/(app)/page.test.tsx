import { render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import Home from "./page";

vi.mock("./welcome", () => ({ Welcome: () => null }));

describe("Home", () => {
  it("shows the app name", () => {
    render(<Home />);
    expect(screen.getByRole("heading", { name: "OurDate" })).toBeInTheDocument();
  });
});
