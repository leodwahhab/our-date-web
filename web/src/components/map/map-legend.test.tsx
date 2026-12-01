import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import type { MarkerKind } from "@/lib/map/features";
import { MapLegend } from "./map-legend";

const all = new Set<MarkerKind>(["planned", "jointVisited", "favorite", "wantToGo", "soloVisited", "plain"]);

describe("MapLegend", () => {
  it("opens from a labelled button and lists every marker type in precedence order", async () => {
    render(<MapLegend visible={all} onToggle={() => {}} partnerInitials="BS" />);
    const button = screen.getByRole("button", { name: "Legend and layers" });
    expect(button).toHaveAttribute("aria-expanded", "false");

    await userEvent.click(button);

    expect(button).toHaveAttribute("aria-expanded", "true");
    const toggles = screen.getAllByRole("checkbox");
    expect(toggles.map((t) => t.getAttribute("aria-label"))).toEqual([
      "Show planned date stop",
      "Show visited together",
      "Show favorite",
      "Show want to go",
      "Show visited on my own",
      "Show places",
    ]);
    expect(screen.getByText("Set by your partner")).toBeInTheDocument();
  });

  it("toggles a marker type", async () => {
    const onToggle = vi.fn();
    const visible = new Set<MarkerKind>(["favorite"]);
    render(<MapLegend visible={visible} onToggle={onToggle} />);
    await userEvent.click(screen.getByRole("button", { name: "Legend and layers" }));

    expect(screen.getByRole("checkbox", { name: "Show favorite" })).toBeChecked();
    expect(screen.getByRole("checkbox", { name: "Show places" })).not.toBeChecked();
    await userEvent.click(screen.getByRole("checkbox", { name: "Show favorite" }));
    expect(onToggle).toHaveBeenCalledWith("favorite", false);
    expect(screen.queryByText("Set by your partner")).not.toBeInTheDocument();
  });

  it("closes with Escape and returns focus to the button", async () => {
    render(<MapLegend visible={all} onToggle={() => {}} />);
    await userEvent.click(screen.getByRole("button", { name: "Legend and layers" }));
    screen.getByRole("checkbox", { name: "Show favorite" }).focus();

    await userEvent.keyboard("{Escape}");

    expect(screen.queryByRole("checkbox")).not.toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Legend and layers" })).toHaveFocus();
  });
});
