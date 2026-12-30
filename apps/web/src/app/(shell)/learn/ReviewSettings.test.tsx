import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { NextIntlClientProvider } from "next-intl";
import { afterEach, expect, it, vi } from "vitest";
import type { components } from "@/api/schema";
import { json } from "@/test/fetchMock";
import messages from "../../../../messages/vi.json";
import { ReviewScreen } from "./ReviewScreen";

afterEach(() => vi.unstubAllGlobals());

it("mục tiêu ghi nhớ hiển thị 90%, lưu hai biên và cập nhật khoảng ôn", async () => {
  const user = userEvent.setup();
  const card = {
    id: crypto.randomUUID(), itemId: crypto.randomUUID(), kind: "WORD", cardType: "MEANING",
    lemma: "water", front: "water", back: "nước",
  } satisfies components["schemas"]["Card"];
  const writes: components["schemas"]["ReviewSettings"][] = [];
  const settings = "/bff/api/v1/me/review-settings";
  const fetchFn = vi.fn(async (request: Request) => {
    const path = new URL(request.url).pathname;
    const value = writes.at(-1)?.desiredRetention ?? 0.90;
    if (path === settings && request.method === "GET") return json(200, { desiredRetention: value });
    if (path === settings && request.method === "PUT") {
      const body = await request.clone().json();
      writes.push(body);
      return json(200, body);
    }
    if (path === "/bff/api/v1/reviews/due") {
      const days = value === 0.97 ? 4 : value === 0.80 ? 37 : 15;
      return json(200, [{ card, intervals: { again: 60, hard: 330, good: 600, easy: days * 86400 } }]);
    }
    throw new Error(`Unexpected request ${request.method} ${path}`);
  });
  vi.stubGlobal("fetch", fetchFn);
  render(
    <NextIntlClientProvider locale="vi" messages={messages}>
      <ReviewScreen close={vi.fn()} />
    </NextIntlClientProvider>,
  );
  await screen.findByText("water");
  const click = async (name: string) => user.click(await screen.findByRole("button", { name }));
  let expected = "90%";
  for (const [choice, interval] of [["80%", "37 ngày"], ["97%", "4 ngày"]] as const) {
    await click("Cài đặt ôn tập");
    const target = await screen.findByRole("combobox", { name: "Mục tiêu ghi nhớ" });
    expect(target).toHaveDisplayValue(expected);
    expect(within(target).getAllByRole("option").map((option) => option.textContent))
      .toEqual(Array.from({ length: 18 }, (_, i) => `${80 + i}%`));
    await user.selectOptions(target, within(target).getByRole("option", { name: choice }));
    await click("Lưu");
    await click("Xem đáp án");
    expect(await screen.findByRole("button", { name: new RegExp(`Easy.*${interval}`) })).toBeVisible();
    expected = choice;
  }
  expect(writes).toEqual([{ desiredRetention: 0.80 }, { desiredRetention: 0.97 }]);
});
