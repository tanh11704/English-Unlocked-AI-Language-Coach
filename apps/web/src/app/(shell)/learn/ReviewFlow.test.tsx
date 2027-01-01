import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { NextIntlClientProvider } from "next-intl";
import { afterEach, expect, it, vi } from "vitest";
import type { DueReview } from "@/api/generated/model";
import { calledRequest, json, mockFetch } from "@/test/fetchMock";
import messages from "../../../../messages/vi.json";
import { ReviewScreen } from "./ReviewScreen";

afterEach(() => vi.unstubAllGlobals());

const due = (lemma: string, meaningVi: string): DueReview => ({
  card: {
    id: crypto.randomUUID(), itemId: crypto.randomUUID(), cardType: "MEANING", kind: "WORD",
    front: lemma, back: "noun", lemma, meaningVi,
  },
  intervals: { again: 60, hard: 330, good: 600, easy: 86400 },
});
const queue = () => [due("apple", "quả táo"), due("book", "quyển sách")];

function open(...responses: Parameters<typeof mockFetch>) {
  const fetchFn = mockFetch(...responses);
  render(
    <NextIntlClientProvider locale="vi" messages={messages}>
      <ReviewScreen close={vi.fn()} />
    </NextIntlClientProvider>,
  );
  return { fetchFn, user: userEvent.setup() };
}

const input = () => screen.getByRole("textbox", { name: "Nhập từ tiếng Anh" });

it("chưa nhớ thì xem được đáp án khi ô còn trống và chỉ chấm Again", async () => {
  const cards = queue();
  const { user, fetchFn } = open(json(200, cards), json(200, {}));
  await screen.findByText("quả táo");
  await user.click(screen.getByRole("button", { name: "Chưa nhớ, xem đáp án" }));
  expect(screen.getByLabelText("Đáp án đúng")).toHaveTextContent("apple");
  expect(screen.getByText("Không sao. Đọc đáp án rồi ôn lại từ này sau nhé.")).toBeVisible();
  expect(screen.queryByText("Chưa đúng")).not.toBeInTheDocument();
  expect(screen.queryByRole("button", { name: /Hard|Good|Easy/ })).not.toBeInTheDocument();
  await user.keyboard("234");
  expect(fetchFn).toHaveBeenCalledTimes(1);
  await user.click(screen.getByRole("button", { name: /Again/ }));
  expect(await screen.findByText("quyển sách")).toBeVisible();
  expect(await calledRequest(fetchFn, 1).json()).toEqual({
    cardId: cards[0].card.id, rating: "AGAIN", clientReviewId: expect.any(String),
  });
});

it("con trỏ ở ô nhập của từng thẻ và chuyển sang kết quả sau khi kiểm tra", async () => {
  const { user } = open(json(200, queue()), json(200, {}));
  await screen.findByText("quả táo");
  expect.soft(input()).toHaveFocus();
  await user.type(input(), "apple{Enter}");
  expect.soft(screen.getByText("Chính xác")).toHaveFocus();
  await user.click(screen.getByRole("button", { name: /Good/ }));
  await screen.findByText("quyển sách");
  await waitFor(() => expect(input()).toHaveFocus());
});

it("tiến độ chỉ tăng sau khi lưu thành công", async () => {
  const { user } = open(json(200, queue()), new Error("mất mạng"), json(200, {}));
  expect(await screen.findByText("Thẻ 1/2")).toBeVisible();
  await user.type(input(), "apple{Enter}");
  await user.click(screen.getByRole("button", { name: /Good/ }));
  await screen.findByRole("alert");
  expect(screen.getByText("Thẻ 1/2")).toBeVisible();
  await user.click(screen.getByRole("button", { name: "Thử lại" }));
  expect(await screen.findByText("Thẻ 2/2")).toBeVisible();
});

it("ôn xong gợi ý nói một câu", async () => {
  const { user } = open(json(200, [due("apple", "quả táo")]), json(200, {}), json(200, []));
  await screen.findByText("quả táo");
  await user.type(input(), "apple{Enter}");
  await user.click(screen.getByRole("button", { name: /Good/ }));
  expect(await screen.findByText("Đã ôn hết thẻ đến hạn")).toBeVisible();
  expect(screen.getByText("Thử nói một câu với một từ vừa ôn nhé.")).toBeVisible();
});

it("mở khi chưa có thẻ đến hạn thì không báo đã ôn hết", async () => {
  open(json(200, []));
  expect(await screen.findByText("Hiện chưa có thẻ đến hạn.")).toBeVisible();
  expect(screen.queryByText("Đã ôn hết thẻ đến hạn")).not.toBeInTheDocument();
});
