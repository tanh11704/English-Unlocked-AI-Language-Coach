import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { renderHook, waitFor } from "@testing-library/react";
import { NextIntlClientProvider } from "next-intl";
import type { ReactNode } from "react";
import { afterEach, describe, expect, it, vi } from "vitest";
import vi_ from "../../messages/vi.json";
import { calledRequest, json, mockFetch, problem } from "@/test/fetchMock";
import { useMe } from "./useMe";

function wrapper({ children }: { children: ReactNode }) {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return (
    <NextIntlClientProvider locale="vi" messages={vi_}>
      <QueryClientProvider client={client}>{children}</QueryClientProvider>
    </NextIntlClientProvider>
  );
}

const user = { id: "u1", email: "an@example.com", displayName: "An", createdAt: "2026-12-22T00:00:00Z" };

describe("useMe", () => {
  afterEach(() => vi.unstubAllGlobals());

  it("gọi /bff/api/v1/me qua client sinh từ OpenAPI và trả user", async () => {
    const fetchFn = mockFetch(json(200, user));
    const { result } = renderHook(() => useMe(), { wrapper });

    await waitFor(() => expect(result.current.data).toEqual(user));
    expect(new URL(calledRequest(fetchFn).url).pathname).toBe("/bff/api/v1/me");
  });

  it("phiên hết hạn: báo câu tiếng Việt dễ hiểu, không lộ mã lỗi", async () => {
    mockFetch(problem(401, "UNAUTHENTICATED"));
    const { result } = renderHook(() => useMe(), { wrapper });

    await waitFor(() => expect(result.current.errorMessage).toBe("Phiên đăng nhập đã hết hạn. Bạn đăng nhập lại nhé."));
  });

  it("mất kết nối: báo thử lại sau, không hiện lỗi thô", async () => {
    mockFetch(new TypeError("Failed to fetch"));
    const { result } = renderHook(() => useMe(), { wrapper });

    await waitFor(() => expect(result.current.errorMessage).toBe("Không kết nối được. Bạn thử lại sau ít phút nhé."));
    expect(result.current.errorMessage).not.toMatch(/fetch|TypeError/i);
  });

  it.each([502, 503])("BFF trả %i: báo lỗi kết nối", async (status) => {
    mockFetch(problem(status, "INTERNAL_ERROR"));
    const { result } = renderHook(() => useMe(), { wrapper });

    await waitFor(() => expect(result.current.errorMessage).toBe("Không kết nối được. Bạn thử lại sau ít phút nhé."));
  });
});
