import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { NextIntlClientProvider } from "next-intl";
import { afterEach, expect, it, vi } from "vitest";
import type { components } from "@/api/schema";
import { calledRequest, json, mockFetch } from "@/test/fetchMock";
import messages from "../../../../messages/vi.json";
import LearnPage from "./page";

vi.mock("next-intl/server", () => ({ getLocale: async () => "vi" }));
vi.mock("next/navigation", () => ({ useRouter: () => ({ refresh: vi.fn() }) }));
afterEach(() => vi.unstubAllGlobals());

it("tự nhớ trước khi lật thẻ, xem bốn khoảng ôn và lưu Good", async () => {
  const card = {
    id: crypto.randomUUID(), itemId: crypto.randomUUID(), front: "water", back: "nước",
    kind: "WORD", lemma: "water", cardType: "MEANING",
  } satisfies components["schemas"]["Card"];
  const due = { card, intervals: { again: 60, hard: 330, good: 600, easy: 15 * 86400 } } satisfies components["schemas"]["DueReview"];
  const fetchFn = mockFetch(json(200, [{ id: crypto.randomUUID(), name: "Đồ uống" }]), json(200, [due]));
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  render(
    <NextIntlClientProvider locale="vi" messages={messages}>
      <QueryClientProvider client={client}>{await LearnPage()}</QueryClientProvider>
    </NextIntlClientProvider>,
  );
  const user = userEvent.setup();
  await screen.findByText("Đồ uống");
  await user.click(await screen.findByRole("button", { name: "Ôn tập" }));
  expect(await screen.findByText("water")).toBeVisible();
  expect(new URL(calledRequest(fetchFn, 1).url).pathname).toBe("/bff/api/v1/reviews/due");
  expect(screen.queryByText("nước")).not.toBeInTheDocument();
  expect(screen.queryByRole("button", { name: /Again|Hard|Good|Easy/ })).not.toBeInTheDocument();
  await user.click(screen.getByRole("button", { name: "Xem đáp án" }));
  expect(await screen.findByText("nước")).toBeVisible();
  for (const name of [/Again.*1 phút/, /Hard.*5 phút 30 giây/, /Good.*10 phút/, /Easy.*15 ngày/]) {
    expect(screen.getByRole("button", { name })).toBeVisible();
  }
  fetchFn.mockImplementationOnce(async (request, init) => {
    const copy = request instanceof Request ? request.clone() : new Request(request, init);
    const body = await copy.json();
    return json(200, {
      cardId: card.id, clientReviewId: body.clientReviewId, reviewedAt: "2026-01-01T00:00:00Z",
      due: "2026-01-01T00:10:00Z", state: "LEARNING", difficulty: 2.1, stability: 3.173,
      retrievabilityBefore: 0,
    });
  }).mockResolvedValueOnce(json(200, []));
  await user.click(screen.getByRole("button", { name: /Good/ }));
  await waitFor(() => expect(fetchFn.mock.calls.length).toBeGreaterThanOrEqual(3));
  const saved = calledRequest(fetchFn, 2);
  expect(new URL(saved.url).pathname).toBe("/bff/api/v1/reviews");
  expect(saved.method).toBe("POST");
  expect(await saved.json()).toMatchObject({
    cardId: card.id, rating: "GOOD", clientReviewId: expect.stringMatching(/^[a-f0-9-]{36}$/i),
  });
  expect(await screen.findByText("Đã ôn hết thẻ đến hạn")).toBeVisible();
});
