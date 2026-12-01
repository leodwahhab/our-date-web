import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { ok, renderWithQuery } from "@/test/query";
import { DownloadMyData } from "./download-my-data";

const mocks = vi.hoisted(() => ({ get: vi.fn() }));

vi.mock("@/lib/api/client", () => ({ api: { GET: mocks.get } }));

describe("DownloadMyData", () => {
  let clicked: HTMLAnchorElement[] = [];

  beforeEach(() => {
    mocks.get.mockReset();
    clicked = [];
    // jsdom has no object URLs.
    URL.createObjectURL = vi.fn(() => "blob:export");
    URL.revokeObjectURL = vi.fn();
    vi.spyOn(HTMLAnchorElement.prototype, "click").mockImplementation(function (this: HTMLAnchorElement) {
      clicked.push(this);
    });
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  it("saves the export as a dated JSON file", async () => {
    mocks.get.mockResolvedValue(
      ok({ format: "ourdate-export/1", exportedAt: "2026-12-01T12:00:00Z", sections: {} }),
    );
    renderWithQuery(<DownloadMyData />);

    await userEvent.click(screen.getByRole("button", { name: "Download my data (JSON)" }));

    await vi.waitFor(() => expect(clicked).toHaveLength(1));
    expect(mocks.get).toHaveBeenCalledWith("/api/me/export");
    expect(clicked[0].download).toBe("ourdate-export-2026-12-01.json");
    expect(clicked[0].href).toBe("blob:export");
  });

  it("explains a failure", async () => {
    mocks.get.mockResolvedValue({ response: new Response(null, { status: 500 }) });
    renderWithQuery(<DownloadMyData />);

    await userEvent.click(screen.getByRole("button", { name: "Download my data (JSON)" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("couldn't prepare your data");
  });
});
