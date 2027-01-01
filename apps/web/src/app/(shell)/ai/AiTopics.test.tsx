import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen } from "@testing-library/react";
import { NextIntlClientProvider } from "next-intl";
import { afterEach, expect, it, vi } from "vitest";
import { json, mockFetch } from "@/test/fetchMock";
import messages from "../../../../messages/vi.json";
import Page from "./page";

afterEach(() => vi.unstubAllGlobals());

async function openAi() {
  mockFetch(json(200, { tags: ["music"] }));
  render(
    <NextIntlClientProvider locale="vi" messages={messages}>
      <QueryClientProvider client={new QueryClient()}><Page /></QueryClientProvider>
    </NextIntlClientProvider>,
  );
  expect(await screen.findByText("Âm nhạc")).toBeVisible();
}

it("nói rõ trò chuyện sắp có và dẫn tới chọn chủ đề", async () => {
  await openAi();
  expect.soft(screen.queryByText(
    "Trò chuyện với AI sắp có. Bây giờ, hãy chọn một chủ đề và tự nói thử 1–2 câu.",
  )).toBeInTheDocument();
  expect.soft(screen.queryByRole("link", { name: "Chọn chủ đề" })).toBeInTheDocument();
});

it("chưa có trò chuyện thì không hiện nút tắt đùa", async () => {
  await openAi();
  expect(screen.queryByRole("button", { name: "Nghiêm túc giúp tôi" })).not.toBeInTheDocument();
});
