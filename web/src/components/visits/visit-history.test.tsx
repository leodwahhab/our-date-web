import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import type { Visit } from "@/lib/visits";
import { VisitHistory } from "./visit-history";

const place = { id: "p1", provider: "osm", providerId: "N1", name: "Cafe", lat: 0, lon: 0, category: "CAFE" as const };
const base = { place, createdAt: "2026-12-01T00:00:00Z", updatedAt: "2026-12-01T00:00:00Z" };
const mine: Visit = {
  ...base,
  id: "v1",
  visitedOn: "2024-03-15",
  withPartner: false,
  joint: false,
  mine: true,
  owner: { id: "a", displayName: "Ana" },
  rating: 4,
  note: "Went alone",
};
const partners: Visit = {
  ...base,
  id: "v2",
  withPartner: true,
  joint: true,
  mine: false,
  owner: { id: "b", displayName: "Bruno" },
  note: "Our spot",
};

describe("VisitHistory", () => {
  it("lists my visits and my partner's visits together", () => {
    render(<VisitHistory visits={[mine, partners]} onEdit={() => {}} onDelete={() => {}} />);

    const [first, second] = within(screen.getByRole("list", { name: "Our visits here" })).getAllByRole("listitem");
    expect(first).toHaveTextContent("You · March 15, 2024");
    expect(first).toHaveTextContent("Just me");
    expect(within(first).getByRole("img", { name: "4 of 5 stars" })).toBeInTheDocument();
    expect(first).toHaveTextContent("Went alone");

    expect(second).toHaveTextContent("Bruno · Some time ago");
    expect(second).toHaveTextContent("Together");
    expect(second).toHaveTextContent("Our spot");
    expect(within(second).queryByRole("button")).not.toBeInTheDocument();
  });

  it("edits, and deletes after confirming", async () => {
    const onEdit = vi.fn();
    const onDelete = vi.fn();
    render(<VisitHistory visits={[mine]} onEdit={onEdit} onDelete={onDelete} />);

    await userEvent.click(screen.getByRole("button", { name: "Edit visit from March 15, 2024" }));
    expect(onEdit).toHaveBeenCalledWith(mine);

    await userEvent.click(screen.getByRole("button", { name: "Delete visit from March 15, 2024" }));
    await userEvent.click(screen.getByRole("button", { name: "Keep it" }));
    expect(onDelete).not.toHaveBeenCalled();

    await userEvent.click(screen.getByRole("button", { name: "Delete visit from March 15, 2024" }));
    await userEvent.click(screen.getByRole("button", { name: "Delete" }));
    expect(onDelete).toHaveBeenCalledWith(mine);
  });

  it("renders nothing without visits", () => {
    const { container } = render(<VisitHistory visits={[]} onEdit={() => {}} onDelete={() => {}} />);
    expect(container).toBeEmptyDOMElement();
  });
});
