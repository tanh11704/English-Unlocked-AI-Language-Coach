import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { NextIntlClientProvider } from "next-intl";
import { afterEach, expect, it, vi } from "vitest";
import en from "../../../../messages/en.json";
import viMessages from "../../../../messages/vi.json";
import { calledRequest, mockFetch } from "@/test/fetchMock";
import ProfilePage from "./page";

vi.mock("next/headers", () => ({ cookies: async () => ({ get: () => undefined }) }));
vi.mock("next/navigation", () => ({ useRouter: () => ({ replace: vi.fn(), refresh: vi.fn() }) }));
vi.mock("next-intl/server", () => ({ getLocale: vi.fn() }));

afterEach(() => vi.unstubAllGlobals());

it.each([
  { locale: "vi", messages: viMessages, label: "Đăng xuất" },
  { locale: "en", messages: en, label: "Log out" },
])("Cá nhân $locale gọi logout và xóa cache me", async ({ locale, messages, label }) => {
  const { getLocale } = await import("next-intl/server");
  vi.mocked(getLocale).mockResolvedValue(locale);
  const user = userEvent.setup();
  const fn = mockFetch(new Response(null, { status: 204 }));
  const client = new QueryClient({ defaultOptions: { queries: { staleTime: Infinity, retry: false } } });
  client.setQueryData(["me"], { displayName: "Minh An" });
  render(
    <NextIntlClientProvider locale={locale} messages={messages}>
      <QueryClientProvider client={client}>{await ProfilePage()}</QueryClientProvider>
    </NextIntlClientProvider>,
  );
  expect(screen.getByText("Minh An")).toBeVisible();
  await user.click(screen.getByRole("button", { name: label }));
  await waitFor(() => expect(client.getQueryData(["me"])).toBeUndefined());
  expect(fn).toHaveBeenCalledTimes(1);
  const request = calledRequest(fn);
  expect(request.method).toBe("POST");
  expect(request.url).toBe(window.location.origin + "/bff/auth/logout");
});
