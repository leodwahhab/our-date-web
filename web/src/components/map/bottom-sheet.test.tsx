import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { BottomSheet, type SnapPoint } from "./bottom-sheet";

function sheet(snap: SnapPoint = "half") {
  const onSnapChange = vi.fn();
  const onClose = vi.fn();
  render(
    <BottomSheet label="Menta Café" snap={snap} onSnapChange={onSnapChange} onClose={onClose}>
      <button type="button">Inside</button>
    </BottomSheet>,
  );
  return { onSnapChange, onClose };
}

describe("BottomSheet", () => {
  it("is a labelled region", () => {
    sheet();
    expect(screen.getByRole("region", { name: "Menta Café" })).toBeInTheDocument();
  });

  it("changes size with the arrow keys on the handle", async () => {
    const { onSnapChange, onClose } = sheet("half");
    screen.getByRole("button", { name: /Resize sheet \(now half\)/ }).focus();

    await userEvent.keyboard("{ArrowUp}");
    expect(onSnapChange).toHaveBeenLastCalledWith("full");
    await userEvent.keyboard("{ArrowDown}");
    expect(onSnapChange).toHaveBeenLastCalledWith("peek");
    expect(onClose).not.toHaveBeenCalled();
  });

  it("closes from peek with the down arrow, Escape or the close button", async () => {
    const { onClose } = sheet("peek");
    screen.getByRole("button", { name: /Resize sheet/ }).focus();
    await userEvent.keyboard("{ArrowDown}");
    expect(onClose).toHaveBeenCalledTimes(1);

    screen.getByRole("button", { name: "Inside" }).focus();
    await userEvent.keyboard("{Escape}");
    expect(onClose).toHaveBeenCalledTimes(2);

    await userEvent.click(screen.getAllByRole("button", { name: "Close" })[0]);
    expect(onClose).toHaveBeenCalledTimes(3);
  });

  it("grows when the handle is activated with Enter", async () => {
    const { onSnapChange } = sheet("peek");
    screen.getByRole("button", { name: /Resize sheet/ }).focus();
    await userEvent.keyboard("{Enter}");
    expect(onSnapChange).toHaveBeenCalledWith("half");
  });
});
