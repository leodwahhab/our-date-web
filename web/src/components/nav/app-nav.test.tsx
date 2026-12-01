import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { useState } from "react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { BottomSheet, type SnapPoint } from "@/components/map/bottom-sheet";
import { AppNav } from "./app-nav";
import { ChromeProvider } from "./chrome";

const nav = vi.hoisted(() => ({ pathname: "/" }));
vi.mock("next/navigation", () => ({ usePathname: () => nav.pathname }));

function renderNav() {
  return render(
    <ChromeProvider>
      <AppNav />
    </ChromeProvider>,
  );
}

const mainNav = () => screen.getByRole("navigation", { name: "Main" });

describe("AppNav", () => {
  beforeEach(() => {
    nav.pathname = "/";
  });

  it("shows the four tabs in order", () => {
    renderNav();
    const links = within(mainNav()).getAllByRole("link").filter((l) => l.textContent);
    expect(links.map((l) => [l.textContent, l.getAttribute("href")])).toEqual([
      ["Map", "/"],
      ["Dates", "/dates"],
      ["Us", "/us"],
      ["Me", "/me"],
    ]);
  });

  it.each([
    ["/", "Map"],
    ["/dates", "Dates"],
    ["/dates/123", "Dates"],
    ["/us", "Us"],
    ["/join/K7M2QX9P", "Us"],
    ["/me", "Me"],
  ])("marks the current tab on %s as %s", (path, label) => {
    nav.pathname = path;
    renderNav();
    const current = within(mainNav()).getAllByRole("link").filter((l) => l.getAttribute("aria-current") === "page");
    expect(current.map((l) => l.textContent)).toEqual([label]);
  });

  it("does not treat /usual as the Us tab", () => {
    nav.pathname = "/usual";
    renderNav();
    expect(within(mainNav()).getByRole("link", { name: "Us" })).not.toHaveAttribute("aria-current");
  });

  it("hides the bottom tab bar while the sheet is full, and comes back when it shrinks or closes", async () => {
    function Harness() {
      const [snap, setSnap] = useState<SnapPoint>("half");
      const [open, setOpen] = useState(true);
      return (
        <ChromeProvider>
          {open && (
            <BottomSheet label="Café" snap={snap} onSnapChange={setSnap} onClose={() => setOpen(false)}>
              <button type="button" onClick={() => setSnap("full")}>
                Make full
              </button>
            </BottomSheet>
          )}
          <AppNav />
        </ChromeProvider>
      );
    }
    render(<Harness />);
    expect(mainNav()).not.toHaveAttribute("data-sheet-full");
    expect(mainNav().className).not.toMatch(/(^|\s)hidden(\s|$)/);

    await userEvent.click(screen.getByRole("button", { name: "Make full" }));
    expect(mainNav()).toHaveAttribute("data-sheet-full", "true");
    // Hidden on phones only; the desktop rail stays.
    expect(mainNav().className).toMatch(/(^|\s)hidden(\s|$)/);
    expect(mainNav().className).toContain("lg:flex");

    await userEvent.click(screen.getAllByRole("button", { name: "Close" })[0]);
    expect(mainNav()).not.toHaveAttribute("data-sheet-full");
  });
});
