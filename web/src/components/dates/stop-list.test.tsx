import { fireEvent, render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { useState } from "react";
import { afterEach, describe, expect, it, vi } from "vitest";
import type { StopDraft } from "@/lib/dates";
import { StopList } from "./stop-list";

function stop(key: string, name: string): StopDraft {
  return {
    key,
    place: { id: key, provider: "osm", providerId: `N${key}`, name, lat: 0, lon: 0, category: "CAFE" },
  };
}

const initial = [stop("a", "Menta Café"), stop("b", "Ibirapuera"), stop("c", "Bar Brahma")];

function Harness({ onChange }: { onChange?: (stops: StopDraft[]) => void }) {
  const [stops, setStops] = useState(initial);
  return (
    <StopList
      stops={stops}
      onChange={(next) => {
        setStops(next);
        onChange?.(next);
      }}
    />
  );
}

function names() {
  return within(screen.getByRole("list", { name: "Stops, in order" }))
    .getAllByRole("listitem")
    .map((li) => li.querySelector(".font-bold")?.textContent);
}

describe("StopList", () => {
  afterEach(() => vi.restoreAllMocks());

  it("moves stops with the move up / move down buttons and keeps focus on the moved stop", async () => {
    render(<Harness />);

    expect(screen.getByRole("button", { name: "Move Menta Café up" })).toBeDisabled();
    await userEvent.click(screen.getByRole("button", { name: "Move Menta Café down" }));
    expect(names()).toEqual(["Ibirapuera", "Menta Café", "Bar Brahma"]);
    expect(screen.getByRole("button", { name: "Move Menta Café down" })).toHaveFocus();
    expect(screen.getByText("Menta Café is now stop 2 of 3.")).toBeInTheDocument();

    await userEvent.click(screen.getByRole("button", { name: "Move Bar Brahma up" }));
    expect(names()).toEqual(["Ibirapuera", "Bar Brahma", "Menta Café"]);
  });

  it("moves a stop with the arrow keys on its handle", async () => {
    render(<Harness />);

    screen.getByRole("button", { name: /Reorder Bar Brahma/ }).focus();
    await userEvent.keyboard("{ArrowUp}{ArrowUp}");

    expect(names()).toEqual(["Bar Brahma", "Menta Café", "Ibirapuera"]);
    expect(screen.getByRole("button", { name: /Reorder Bar Brahma, stop 1 of 3/ })).toHaveFocus();
  });

  it("reorders by dragging the handle", () => {
    vi.spyOn(HTMLElement.prototype, "offsetHeight", "get").mockReturnValue(56);
    const onChange = vi.fn();
    render(<Harness onChange={onChange} />);

    const handle = screen.getByRole("button", { name: /Reorder Menta Café/ });
    fireEvent.pointerDown(handle, { clientY: 100, pointerId: 1 });
    // Two rows down (56px + 8px gap each).
    fireEvent.pointerMove(handle, { clientY: 230, pointerId: 1 });
    fireEvent.pointerUp(handle, { clientY: 230, pointerId: 1 });

    expect(onChange).toHaveBeenCalledTimes(1);
    expect(names()).toEqual(["Ibirapuera", "Bar Brahma", "Menta Café"]);
  });

  it("a short drag changes nothing", () => {
    vi.spyOn(HTMLElement.prototype, "offsetHeight", "get").mockReturnValue(56);
    const onChange = vi.fn();
    render(<Harness onChange={onChange} />);

    const handle = screen.getByRole("button", { name: /Reorder Ibirapuera/ });
    fireEvent.pointerDown(handle, { clientY: 100, pointerId: 1 });
    fireEvent.pointerMove(handle, { clientY: 110, pointerId: 1 });
    fireEvent.pointerUp(handle, { clientY: 110, pointerId: 1 });

    expect(onChange).not.toHaveBeenCalled();
  });

  it("removes a stop", async () => {
    render(<Harness />);

    await userEvent.click(screen.getByRole("button", { name: "Remove Ibirapuera" }));

    expect(names()).toEqual(["Menta Café", "Bar Brahma"]);
    expect(screen.getByText("Removed Ibirapuera.")).toBeInTheDocument();
  });
});
