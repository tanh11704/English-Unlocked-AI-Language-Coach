import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { NextIntlClientProvider } from "next-intl";
import { afterEach, describe, expect, it, vi } from "vitest";
import en from "../../../../messages/en.json";
import viMessages from "../../../../messages/vi.json";
import { calledRequest, json, mockFetch, problem } from "@/test/fetchMock";
import ProfilePage from "./page";

vi.mock("next/headers", () => ({ cookies: async () => ({ get: () => undefined }) }));
vi.mock("next/navigation", () => ({ useRouter: () => ({ refresh: vi.fn() }) }));
vi.mock("next-intl/server", () => ({ getLocale: vi.fn() }));

const learner = {
  id: "fb539af9-6119-41b0-849f-42dd50f39591",
  displayName: "Minh An",
  email: "an@example.com",
  createdAt: "2026-12-22T00:00:00Z",
};

afterEach(() => vi.unstubAllGlobals());

describe.each([
  { locale: "vi", messages: viMessages, loading: "Đang tải hồ sơ", retry: "Thử lại" },
  { locale: "en", messages: en, loading: "Loading profile", retry: "Try again" },
])("Cá nhân $locale", ({ locale, messages, loading, retry }) => {
  async function renderProfile() {
    const { getLocale } = await import("next-intl/server");
    vi.mocked(getLocale).mockResolvedValue(locale);
    const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    render(
      <NextIntlClientProvider locale={locale} messages={messages}>
        <QueryClientProvider client={client}>{await ProfilePage()}</QueryClientProvider>
      </NextIntlClientProvider>,
    );
    return client;
  }

  it("hiện trạng thái tải khi chờ hồ sơ", async () => {
    vi.stubGlobal("fetch", () => new Promise<Response>(() => {}));
    await renderProfile();
    expect(screen.getByRole("status")).toHaveTextContent(loading);
  });

  it("hiện tên từ BFF và lưu vào cache me", async () => {
    const fetchFn = mockFetch(json(200, learner));
    const client = await renderProfile();
    expect(await screen.findByText(learner.displayName)).toBeVisible();
    expect(new URL(calledRequest(fetchFn).url).pathname).toBe("/bff/api/v1/me");
    expect(client.getQueryData(["me"])).toEqual(learner);
    expect(screen.queryByText(learner.email)).not.toBeInTheDocument();
  });

  it("báo lỗi kết nối và thử lại thành công", async () => {
    const user = userEvent.setup();
    const fetchFn = mockFetch(problem(502, "INTERNAL_ERROR"), json(200, learner));
    await renderProfile();
    expect(await screen.findByRole("alert")).toHaveTextContent(messages.errors.network);
    await user.click(screen.getByRole("button", { name: retry }));
    expect(await screen.findByText(learner.displayName)).toBeVisible();
    expect(fetchFn).toHaveBeenCalledTimes(2);
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();
  });
});
