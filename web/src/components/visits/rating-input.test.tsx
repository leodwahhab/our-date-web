import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { useState } from "react";
import { describe, expect, it } from "vitest";
import { RatingInput, RatingStars } from "./rating-input";

function Harness({ initial = null }: { initial?: number | null }) {
  const [value, setValue] = useState<number | null>(initial);
  return <RatingInput value={value} onChange={setValue} />;
}

describe("RatingInput", () => {
  it("is a labelled radio group from 1 to 5 stars plus no rating", () => {
    render(<Harness />);

    expect(screen.getByRole("group", { name: "How was it?" })).toBeInTheDocument();
    const radios = screen.getAllByRole("radio");
    expect(radios.map((r) => r.getAttribute("value"))).toEqual(["1", "2", "3", "4", "5", ""]);
    expect(screen.getByRole("radio", { name: "1 star" })).toBeInTheDocument();
    expect(screen.getByRole("radio", { name: "No rating" })).toBeChecked();
    expect(screen.getByText("Not rated")).toBeInTheDocument();
  });

  it("picks and clears a rating, and says it in words", async () => {
    render(<Harness />);

    await userEvent.click(screen.getByRole("radio", { name: "3 stars" }));
    expect(screen.getByRole("radio", { name: "3 stars" })).toBeChecked();
    expect(screen.getByText("3 of 5")).toBeInTheDocument();

    await userEvent.click(screen.getByRole("radio", { name: "No rating" }));
    expect(screen.getByRole("radio", { name: "3 stars" })).not.toBeChecked();
    expect(screen.getByText("Not rated")).toBeInTheDocument();
  });

  it("works from the keyboard", async () => {
    render(<Harness initial={2} />);

    screen.getByRole("radio", { name: "2 stars" }).focus();
    await userEvent.keyboard("{ArrowRight}");

    expect(screen.getByRole("radio", { name: "3 stars" })).toBeChecked();
    expect(screen.getByRole("radio", { name: "3 stars" })).toHaveFocus();
  });
});

describe("RatingStars", () => {
  it("reads as a number, not only filled shapes", () => {
    render(<RatingStars rating={4} />);
    expect(screen.getByRole("img", { name: "4 of 5 stars" })).toBeInTheDocument();
  });
});
