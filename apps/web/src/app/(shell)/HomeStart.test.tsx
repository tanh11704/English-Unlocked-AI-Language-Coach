import { screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, expect, it, vi } from "vitest";
import { json } from "@/test/fetchMock";
import { renderWithIntl } from "@/test/renderWithIntl";
import HomePage from "./page";

vi.mock("next-intl/server", () => ({ getLocale: async () => "vi" }));
afterEach(() => vi.unstubAllGlobals());

const deck = { id: crypto.randomUUID(), name: "Trái cây" };
const due = {
  card: {
    id: crypto.randomUUID(), itemId: crypto.randomUUID(), cardType: "MEANING", kind: "WORD",
    front: "apple", back: "noun", lemma: "apple", meaningVi: "quả táo",
  },
  intervals: { again: 60, hard: 330, good: 600, easy: 86400 },
};

function openHome(state: { reviews: unknown[]; decks: unknown[]; offline?: boolean }) {
  vi.stubGlobal("fetch", vi.fn(async (input: RequestInfo | URL) => {
    if (state.offline) throw new Error("mất mạng");
    const path = new URL(input instanceof Request ? input.url : String(input), location.href).pathname;
    return json(200, path.endsWith("/reviews/due") ? state.reviews : state.decks);
  }));
  renderWithIntl(<HomePage />);
}

const links = { review: "Ôn tập", create: "Tạo bộ thẻ đầu tiên", add: "Thêm thẻ" };
const shown = () => Object.values(links).filter((name) => screen.queryByRole("link", { name }));

it("có thẻ đến hạn thì mời ôn tập", async () => {
  openHome({ reviews: [due], decks: [deck] });
  expect(await screen.findByRole("link", { name: links.review })).toBeVisible();
  expect(shown()).toEqual([links.review]);
});

it("chưa có bộ thẻ thì mời tạo bộ đầu tiên", async () => {
  openHome({ reviews: [], decks: [] });
  expect(await screen.findByRole("link", { name: links.create })).toBeVisible();
  expect(shown()).toEqual([links.create]);
});

it("có bộ thẻ nhưng chưa đến hạn thì mời thêm thẻ", async () => {
  openHome({ reviews: [], decks: [deck] });
  expect(await screen.findByRole("link", { name: links.add })).toHaveAttribute("href", "/learn");
  expect(screen.getByText("Hiện chưa có thẻ đến hạn. Bạn có thể thêm một từ muốn dùng.")).toBeVisible();
  expect(shown()).toEqual([links.add]);
});

it("lỗi tải thì cho thử lại, không đoán là chưa có bộ thẻ", async () => {
  const state = { reviews: [due], decks: [deck], offline: true };
  openHome(state);
  const retry = await screen.findByRole("button", { name: "Thử lại" });
  expect(shown()).toEqual([]);
  state.offline = false;
  await userEvent.click(retry);
  await waitFor(() => expect(shown()).toEqual([links.review]));
});
