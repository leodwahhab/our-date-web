import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { buildVisitedOn, localToday, VisitForm } from "./visit-form";

const visit = {
  id: "v1",
  place: { id: "p1", provider: "osm", providerId: "N1", name: "Cafe", lat: 0, lon: 0, category: "CAFE" as const },
  visitedOn: "2023",
  withPartner: false,
  joint: false,
  mine: true,
  owner: { id: "a", displayName: "Ana" },
  createdAt: "2026-12-01T00:00:00Z",
  updatedAt: "2026-12-01T00:00:00Z",
};

describe("VisitForm", () => {
  it("logs a visit with no date, no rating and no note when solo", async () => {
    const onSubmit = vi.fn();
    render(<VisitForm onSubmit={onSubmit} onCancel={() => {}} />);

    expect(screen.queryByRole("switch")).not.toBeInTheDocument();
    expect(screen.getByText(/Only you can see this note/)).toBeInTheDocument();
    expect(screen.getByRole("radio", { name: "No date" })).toBeChecked();
    await userEvent.click(screen.getByRole("button", { name: "Save visit" }));

    expect(onSubmit).toHaveBeenCalledWith({
      visitedOn: undefined,
      withPartner: false,
      rating: undefined,
      note: undefined,
    });
  });

  it("explains who sees the note as the partner toggle changes", async () => {
    render(<VisitForm partnerName="Bruno" onSubmit={() => {}} onCancel={() => {}} />);

    const toggle = screen.getByRole("switch", { name: "With Bruno" });
    expect(toggle).not.toBeChecked();
    expect(screen.getByLabelText(/Note/)).toHaveAccessibleDescription(
      'Only you can see this note. Turn on "With Bruno" to share it.',
    );
    await userEvent.click(toggle);
    expect(screen.getByLabelText(/Note/)).toHaveAccessibleDescription("Bruno can see this note too.");
  });

  it("supports a day, a month or just a year, and refuses the future", async () => {
    const onSubmit = vi.fn();
    render(<VisitForm onSubmit={onSubmit} onCancel={() => {}} />);

    await userEvent.click(screen.getByRole("radio", { name: "A year" }));
    await userEvent.clear(screen.getByLabelText("Year"));
    await userEvent.type(screen.getByLabelText("Year"), "2999");
    await userEvent.click(screen.getByRole("button", { name: "Save visit" }));
    expect(screen.getByRole("alert")).toHaveTextContent("still ahead of us");
    expect(onSubmit).not.toHaveBeenCalled();

    await userEvent.clear(screen.getByLabelText("Year"));
    await userEvent.type(screen.getByLabelText("Year"), "2019");
    await userEvent.click(screen.getByRole("button", { name: "Save visit" }));
    expect(onSubmit).toHaveBeenLastCalledWith(expect.objectContaining({ visitedOn: "2019" }));

    await userEvent.click(screen.getByRole("radio", { name: "A day" }));
    expect(screen.getByLabelText("Day")).toHaveAttribute("max", localToday());
  });

  it("prefills an existing visit and keeps 'with partner' when the toggle isn't shown", async () => {
    const onSubmit = vi.fn();
    render(
      <VisitForm
        visit={{ ...visit, withPartner: true, rating: 3, note: "With my ex" }}
        onSubmit={onSubmit}
        onCancel={() => {}}
      />,
    );

    expect(screen.getByRole("form", { name: "Edit visit" })).toBeInTheDocument();
    expect(screen.getByRole("radio", { name: "A year" })).toBeChecked();
    expect(screen.getByLabelText("Year")).toHaveValue("2023");
    expect(screen.getByRole("radio", { name: "3 stars" })).toBeChecked();
    await userEvent.click(screen.getByRole("button", { name: "Save changes" }));

    expect(onSubmit).toHaveBeenCalledWith({ visitedOn: "2023", withPartner: true, rating: 3, note: "With my ex" });
  });

  it("shows a save error and cancels", async () => {
    const onCancel = vi.fn();
    render(<VisitForm error={new Error("boom")} onSubmit={() => {}} onCancel={onCancel} />);

    expect(screen.getByRole("alert")).toHaveTextContent("Something went wrong");
    await userEvent.click(screen.getByRole("button", { name: "Cancel" }));
    expect(onCancel).toHaveBeenCalled();
  });
});

describe("buildVisitedOn", () => {
  const today = "2026-12-01";

  it("builds the API form for each precision", () => {
    expect(buildVisitedOn({ precision: "none", day: "", month: "3", year: "2024" }, today)).toEqual({});
    expect(buildVisitedOn({ precision: "month", day: "", month: "3", year: "2024" }, today)).toEqual({
      visitedOn: "2024-03",
    });
    expect(buildVisitedOn({ precision: "day", day: "2026-12-01", month: "", year: "" }, today)).toEqual({
      visitedOn: "2026-12-01",
    });
    expect(buildVisitedOn({ precision: "month", day: "", month: "12", year: "2026" }, today)).toEqual({
      visitedOn: "2026-12",
    });
  });

  it("rejects incomplete and future dates", () => {
    expect(buildVisitedOn({ precision: "day", day: "", month: "", year: "" }, today).error).toBeDefined();
    expect(buildVisitedOn({ precision: "year", day: "", month: "", year: "24" }, today).error).toBeDefined();
    expect(buildVisitedOn({ precision: "day", day: "2026-12-02", month: "", year: "" }, today).error).toBeDefined();
    expect(buildVisitedOn({ precision: "month", day: "", month: "1", year: "2027" }, today).error).toBeDefined();
  });
});
