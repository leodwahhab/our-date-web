import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { DeleteAccount } from "./delete-account";

const mocks = vi.hoisted(() => ({
  apiDelete: vi.fn(),
  signOut: vi.fn(),
  assign: vi.fn(),
}));

vi.mock("@/lib/api/client", () => ({ api: { DELETE: mocks.apiDelete } }));
vi.mock("@/lib/auth/actions", () => ({ signOut: mocks.signOut }));

function renderIt() {
  const client = new QueryClient({ defaultOptions: { mutations: { retry: false } } });
  return render(
    <QueryClientProvider client={client}>
      <DeleteAccount />
    </QueryClientProvider>,
  );
}

async function openAndType(word: string) {
  await userEvent.click(screen.getByRole("button", { name: "Delete my account and data" }));
  await userEvent.type(screen.getByLabelText(/type delete to confirm/i), word);
}

describe("DeleteAccount", () => {
  beforeEach(() => {
    mocks.apiDelete.mockReset().mockResolvedValue({ response: new Response(null, { status: 204 }) });
    mocks.signOut.mockReset().mockResolvedValue(undefined);
    mocks.assign.mockReset();
    vi.stubGlobal("location", { ...window.location, assign: mocks.assign });
  });

  it("explains what happens before deleting", async () => {
    renderIt();
    await userEvent.click(screen.getByRole("button", { name: "Delete my account and data" }));

    expect(screen.getByText(/you leave it first/i)).toBeInTheDocument();
    expect(screen.getByText(/can't be undone/i)).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Permanently delete everything" })).toBeDisabled();
  });

  it("needs the confirmation word", async () => {
    renderIt();
    await openAndType("delete");

    expect(screen.getByRole("button", { name: "Permanently delete everything" })).toBeDisabled();
    expect(mocks.apiDelete).not.toHaveBeenCalled();
  });

  it("deletes, signs out and leaves", async () => {
    renderIt();
    await openAndType("DELETE");
    await userEvent.click(screen.getByRole("button", { name: "Permanently delete everything" }));

    await vi.waitFor(() => expect(mocks.assign).toHaveBeenCalledWith("/login?deleted=1"));
    expect(mocks.apiDelete).toHaveBeenCalledWith("/api/me");
    expect(mocks.signOut).toHaveBeenCalled();
  });

  it("keeps the user signed in when the deletion fails", async () => {
    mocks.apiDelete.mockResolvedValue({ response: new Response(null, { status: 500 }) });
    renderIt();
    await openAndType("DELETE");
    await userEvent.click(screen.getByRole("button", { name: "Permanently delete everything" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Nothing was removed");
    expect(mocks.signOut).not.toHaveBeenCalled();
    expect(mocks.assign).not.toHaveBeenCalled();
  });
});
