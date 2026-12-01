import { fireEvent, render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { Avatar, initials } from "./avatar";

describe("initials", () => {
  it.each([
    ["Ana Lima", "AL"],
    ["ana maria lima", "AL"],
    ["bruno.souza", "B"],
    ["  Élise  ", "É"],
    ["", "?"],
  ])("%s -> %s", (name, expected) => {
    expect(initials(name)).toBe(expected);
  });
});

describe("Avatar", () => {
  it("shows the Google photo when there is one", () => {
    render(<Avatar name="Ana Lima" avatarUrl="https://lh3.googleusercontent.com/a/x" />);
    const img = screen.getByRole("img", { name: "Ana Lima" });
    expect(img.tagName).toBe("IMG");
    expect(img).toHaveAttribute("src", "https://lh3.googleusercontent.com/a/x");
  });

  it("shows initials without a photo", () => {
    render(<Avatar name="Ana Lima" avatarUrl={null} />);
    expect(screen.getByRole("img", { name: "Ana Lima" })).toHaveTextContent("AL");
  });

  it("falls back to initials when the photo fails to load", () => {
    render(<Avatar name="Ana Lima" avatarUrl="https://broken.example/x.png" />);
    fireEvent.error(screen.getByRole("img", { name: "Ana Lima" }));
    expect(screen.getByRole("img", { name: "Ana Lima" })).toHaveTextContent("AL");
  });
});
