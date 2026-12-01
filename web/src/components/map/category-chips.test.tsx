import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { CategoryChips } from "./category-chips";

describe("CategoryChips", () => {
  it("shows which category is on", () => {
    render(<CategoryChips active="BAR" onChange={() => {}} />);
    expect(screen.getByRole("button", { name: "Bars" })).toHaveAttribute("aria-pressed", "true");
    expect(screen.getByRole("button", { name: "Restaurants" })).toHaveAttribute("aria-pressed", "false");
  });

  it("turns a category on, and off again", async () => {
    const onChange = vi.fn();
    const { rerender } = render(<CategoryChips active={null} onChange={onChange} />);

    await userEvent.click(screen.getByRole("button", { name: "Parks" }));
    expect(onChange).toHaveBeenLastCalledWith("PARK");

    rerender(<CategoryChips active="PARK" onChange={onChange} />);
    await userEvent.click(screen.getByRole("button", { name: "Parks" }));
    expect(onChange).toHaveBeenLastCalledWith(null);
  });

  it("works from the keyboard", async () => {
    const onChange = vi.fn();
    render(<CategoryChips active={null} onChange={onChange} />);

    await userEvent.tab();
    await userEvent.keyboard("{Enter}");
    expect(onChange).toHaveBeenCalledWith("RESTAURANT");
  });
});
