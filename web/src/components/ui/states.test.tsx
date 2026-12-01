import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { EmptyState, ErrorState, LoadingState } from "./states";

describe("LoadingState", () => {
  it("is a labelled status", () => {
    render(<LoadingState label="Loading our couple" />);
    expect(screen.getByRole("status", { name: "Loading our couple" })).toBeInTheDocument();
  });
});

describe("ErrorState", () => {
  it("is an alert with a retry", async () => {
    const onRetry = vi.fn();
    render(<ErrorState title="We couldn't load your profile." description="Check your connection." onRetry={onRetry} />);
    const alert = screen.getByRole("alert");
    expect(alert).toHaveTextContent("We couldn't load your profile.");
    expect(alert).toHaveTextContent("Check your connection.");
    await userEvent.click(screen.getByRole("button", { name: "Try again" }));
    expect(onRetry).toHaveBeenCalledOnce();
  });

  it("has no buttons without a retry or actions", () => {
    render(<ErrorState title="Oops." />);
    expect(screen.queryByRole("button")).not.toBeInTheDocument();
  });
});

describe("EmptyState", () => {
  it("shows the title, the hint and one next action", () => {
    render(
      <EmptyState
        title="No places yet"
        description="Search a place you love and add it to your favorites."
        action={<a href="/somewhere">Open our map</a>}
      />,
    );
    expect(screen.getByText("No places yet")).toBeInTheDocument();
    expect(screen.getByText("Search a place you love and add it to your favorites.")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Open our map" })).toHaveAttribute("href", "/somewhere");
  });
});
