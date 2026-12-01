import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { useState } from "react";
import { describe, expect, it, vi } from "vitest";
import { DateEditor, draftProblem, type DateDraft } from "./date-editor";

const cafe = { id: "p1", provider: "osm", providerId: "N1", name: "Menta Café", lat: 0, lon: 0, category: "CAFE" as const };
const park = { id: "p2", provider: "osm", providerId: "W2", name: "Ibirapuera", lat: 0, lon: 0, category: "PARK" as const };

const filled: DateDraft = {
  title: "Friday night",
  startsAt: "2026-12-04T19:00",
  travelMode: "WALK",
  stops: [
    { key: "a", place: cafe },
    { key: "b", place: park },
  ],
  note: "",
};

function Harness({ initial, onSave }: { initial: DateDraft; onSave: (draft: DateDraft) => void }) {
  const [draft, setDraft] = useState(initial);
  return <DateEditor draft={draft} onChange={setDraft} modes={["WALK", "DRIVE"]} onSave={() => onSave(draft)} />;
}

describe("DateEditor", () => {
  it("says what is missing before we can save", () => {
    expect(draftProblem({ ...filled, title: " " })).toBe("Give our date a name.");
    expect(draftProblem({ ...filled, startsAt: "" })).toBe("Pick a day and time.");
    expect(draftProblem({ ...filled, stops: [] })).toBe("Add at least one stop.");
    expect(draftProblem(filled)).toBeNull();
  });

  it("edits the plan, reorders stops and saves", async () => {
    const onSave = vi.fn();
    render(<Harness initial={filled} onSave={onSave} />);

    await userEvent.clear(screen.getByLabelText("What are we doing?"));
    await userEvent.type(screen.getByLabelText("What are we doing?"), "Sunday stroll");
    await userEvent.click(screen.getByRole("radio", { name: "Drive" }));
    await userEvent.click(screen.getByRole("button", { name: "Move Ibirapuera up" }));
    await userEvent.type(screen.getByLabelText("My note"), "Bring a jacket");
    await userEvent.click(screen.getByRole("button", { name: "Save our date" }));

    expect(onSave).toHaveBeenCalledWith(
      expect.objectContaining({
        title: "Sunday stroll",
        travelMode: "DRIVE",
        note: "Bring a jacket",
        stops: [expect.objectContaining({ key: "b" }), expect.objectContaining({ key: "a" })],
      }),
    );
  });

  it("cannot save without stops", () => {
    render(<Harness initial={{ ...filled, stops: [] }} onSave={vi.fn()} />);

    expect(screen.getByText("Search for a place above and add it as our first stop.")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Save our date" })).toBeDisabled();
    expect(screen.getByText("Add at least one stop.")).toBeInTheDocument();
  });

  it("shows a done date read-only, with my partner's note", () => {
    render(
      <DateEditor
        draft={filled}
        onChange={() => {}}
        modes={["WALK"]}
        status="DONE"
        onSave={() => {}}
        partnerNotes={[
          { author: { id: "b", displayName: "Bruno" }, mine: false, body: "Best night", updatedAt: "2026-12-05T00:00:00Z" },
        ]}
      />,
    );

    expect(screen.getByText("We went. The plan stays as it was.")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /Save/ })).not.toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Move Ibirapuera up" })).toBeDisabled();
    expect(screen.getByRole("list", { name: "Notes from my partner" })).toHaveTextContent("Bruno: Best night");
  });
});
