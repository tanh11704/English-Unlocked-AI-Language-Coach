import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { NextIntlClientProvider } from "next-intl";
import { afterEach, expect, it, vi } from "vitest";
import type { DueReview } from "@/api/generated/model";
import { calledRequest, json, mockFetch } from "@/test/fetchMock";
import messages from "../../../../messages/vi.json";
import { ReviewScreen } from "./ReviewScreen";

afterEach(() => vi.unstubAllGlobals());

async function answer(typed: string, lemma = "apple") {
  const card = {
    id: crypto.randomUUID(), itemId: crypto.randomUUID(), cardType: "MEANING",
    front: lemma, back: "noun", lemma, kind: "WORD",
    meaningVi: lemma === "apple" ? "quả táo" : "quyển sách",
  } as const;
  const due: DueReview = { card, intervals: { again: 60, hard: 330, good: 600, easy: 86400 } };
  const fetchFn = mockFetch(json(200, [due]), json(200, {}), json(200, []));
  const user = userEvent.setup();
  render(
    <NextIntlClientProvider locale="vi" messages={messages}>
      <ReviewScreen close={vi.fn()} />
    </NextIntlClientProvider>,
  );
  await screen.findByText(card.meaningVi);
  const input = screen.getByRole("textbox", { name: "Nhập từ tiếng Anh" });
  await user.type(input, typed);
  expect(screen.queryByText(lemma)).not.toBeInTheDocument();
  expect(screen.queryByText(/Đáp án đúng/)).not.toBeInTheDocument();
  await user.click(screen.getByRole("button", { name: "Kiểm tra" }));
  expect(fetchFn).toHaveBeenCalledTimes(1);
  return { user, fetchFn, card };
}

it.each([
  ["apple", " Apple ", "Chính xác"],
  ["apple", "aple", "Gần đúng"],
  ["apple", "applee", "Gần đúng"],
  ["apple", "appla", "Gần đúng"],
  ["book", "bok", "Chưa đúng"],
  ["apple", "appel", "Chưa đúng"],
])("AC1 %s nhận câu trả lời %s → %s", async (lemma, typed, result) => {
  await answer(typed, lemma);
  expect(screen.getByText(result)).toBeVisible();
  if (result === "Gần đúng") {
    expect(screen.getByText(/Gợi ý.*Hard/)).toBeVisible();
  } else {
    expect(screen.queryByText(/Gợi ý.*Hard/)).not.toBeInTheDocument();
  }
});

it("AC1 chỉ gửi Good khi người học chọn khác gợi ý Hard", async () => {
  const { user, fetchFn, card } = await answer("aple");
  expect(screen.getByText(/Gợi ý.*Hard/)).toBeVisible();
  await user.click(screen.getByRole("button", { name: /Good/ }));
  expect(await screen.findByText("Đã ôn hết thẻ đến hạn")).toBeVisible();
  expect(await calledRequest(fetchFn, 1).json()).toEqual({
    cardId: card.id, rating: "GOOD", clientReviewId: expect.any(String),
  });
});

it.each([
  ["aple", "Thiếu chữ p", "", "p"],
  ["applee", "Thừa chữ e", "e", ""],
  ["appla", "Thay chữ a bằng e", "a", "e"],
])("AC2 hiển thị cả hai dòng và mô tả lỗi %s → %s", async (typed, correction, removed, added) => {
  await answer(typed);
  const actual = screen.getByLabelText("Bạn gõ");
  const expected = screen.getByLabelText("Đáp án đúng");
  expect(actual).toHaveTextContent(typed);
  expect(expected).toHaveTextContent("apple");
  expect(actual.querySelector("del")?.textContent ?? "").toBe(removed);
  expect(expected.querySelector("ins")?.textContent ?? "").toBe(added);
  expect(screen.getByText(correction)).toBeVisible();
});
