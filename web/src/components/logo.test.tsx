import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { Logo } from "./logo";

describe("Logo", () => {
  it("renders the full logo with its name", () => {
    render(<Logo height={36} />);
    const img = screen.getByRole("img", { name: "OurDate" });
    expect(img).toHaveAttribute("src", "/brand/logo.svg");
    expect(img).toHaveAttribute("height", "36");
    expect(img).toHaveAttribute("width", "134");
  });

  it("renders the mark, decorative when labelled elsewhere", () => {
    const { container } = render(<Logo variant="mark" alt="" />);
    expect(container.querySelector("img")).toHaveAttribute("src", "/brand/mark.svg");
    expect(screen.queryByRole("img")).not.toBeInTheDocument();
  });
});
