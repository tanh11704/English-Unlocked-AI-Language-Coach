import { afterEach, describe, expect, it, vi } from "vitest";
import { calledRequest, json, mockFetch, problem } from "@/test/fetchMock";
import { bffUrl, customFetch } from "./client";
import { ApiError, errorMessageKey } from "./errors";

describe("customFetch và ánh xạ lỗi RFC 9457", () => {
  afterEach(() => vi.unstubAllGlobals());

  it("gọi đúng URL qua BFF và trả JSON khi thành công", async () => {
    const fetchFn = mockFetch(json(200, { displayName: "An" }));
    const data = await customFetch<{ displayName: string }>("/api/v1/me");
    expect(data).toEqual({ displayName: "An" });
    expect(calledRequest(fetchFn).url).toBe(bffUrl("/api/v1/me"));
  });

  it("trả undefined với phản hồi 204 No Content", async () => {
    mockFetch(new Response(null, { status: 204 }));
    const data = await customFetch<undefined>("/api/v1/me/learner-profile");
    expect(data).toBeUndefined();
  });

  it("chuyển tiếp AbortSignal và cache: no-store xuống fetch", async () => {
    const controller = new AbortController();
    const fetchFn = mockFetch(json(200, []));
    await customFetch("/api/v1/reviews/due", { cache: "no-store", signal: controller.signal });
    const req = calledRequest(fetchFn);
    expect(req.cache).toBe("no-store");
    expect(req.signal).toBeDefined();
    controller.abort();
    expect(req.signal.aborted).toBe(true);
  });

  it.each([
    [400, "INVALID_REQUEST", "generic"],
    [401, "UNAUTHENTICATED", "sessionExpired"],
    [404, "SRS_CARD_NOT_FOUND", "generic"],
    [409, "VOCABULARY_DUPLICATE_ITEM", "generic"],
    [500, "INTERNAL_ERROR", "generic"],
    [502, "INTERNAL_ERROR", "network"],
    [503, "INTERNAL_ERROR", "network"],
  ] as const)(
    "HTTP %i (%s) ném ApiError và ánh xạ key '%s'",
    async (status, code, expectedKey) => {
      mockFetch(...(status === 401 ? [problem(status, code), problem(401, "UNAUTHENTICATED")] : [problem(status, code)]));
      let caught: unknown;
      try {
        await customFetch("/api/v1/me");
      } catch (error) {
        caught = error;
      }
      expect(caught).toBeInstanceOf(ApiError);
      expect((caught as ApiError).status).toBe(status);
      expect((caught as ApiError).errorCode).toBe(code);
      expect(errorMessageKey(caught)).toBe(expectedKey);
      expect(errorMessageKey(caught)).not.toContain(code);
    },
  );

  it("TypeError (lỗi mạng) ánh xạ về key 'network'", () => {
    expect(errorMessageKey(new TypeError("Failed to fetch"))).toBe("network");
  });
});
