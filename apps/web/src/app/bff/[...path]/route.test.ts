// @vitest-environment node
import { NextRequest } from "next/server";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { calledRequest, json, mockFetch, problem } from "@/test/fetchMock";
import { DELETE, GET, POST } from "./route";

const APP = "http://localhost:3000";
const user = { id: "u1", email: "an@example.com", displayName: "An", createdAt: "2026-12-22T00:00:00Z" };

function call(handler: typeof GET, path: string, init: ConstructorParameters<typeof NextRequest>[1] = {}) {
  const request = new NextRequest(`${APP}/bff/${path}`, init);
  return handler(request, { params: Promise.resolve({ path: path.split("/") }) });
}

describe("BFF proxy /bff/[...path]", () => {
  beforeEach(() => vi.stubEnv("API_URL", "http://backend:8080"));
  afterEach(() => {
    vi.unstubAllEnvs();
    vi.unstubAllGlobals();
  });

  it("GET /me: gắn Bearer từ cookie httpOnly, không chuyển cookie trình duyệt sang backend", async () => {
    const fetchFn = mockFetch(json(200, user));
    const response = await call(GET, "api/v1/me", { headers: { cookie: "eu_access=tok-123; eu_theme=dark" } });

    const forwarded = calledRequest(fetchFn);
    expect(forwarded.url).toBe("http://backend:8080/api/v1/me");
    expect(forwarded.method).toBe("GET");
    expect(forwarded.headers.get("authorization")).toBe("Bearer tok-123");
    expect(forwarded.headers.get("cookie")).toBeNull();

    expect(response.status).toBe(200);
    expect(await response.json()).toEqual(user);
    expect(response.headers.get("set-cookie")).toBeNull();
  });

  it.each([
    ["eu_access=t; NEXT_LOCALE=en", "en"],
    ["eu_access=t; NEXT_LOCALE=vi", "vi"],
    ["eu_access=t", "vi"],
    ["eu_access=t; NEXT_LOCALE=fr", "vi"],
  ])("Accept-Language gửi backend theo locale của app (cookie %s → %s), bỏ qua ngôn ngữ trình duyệt (D4)", async (cookie, expected) => {
    const fetchFn = mockFetch(json(200, user));
    await call(GET, "api/v1/me", { headers: { cookie, "accept-language": "ja-JP,ja;q=0.9" } });
    expect(calledRequest(fetchFn).headers.get("accept-language")).toBe(expected);
  });

  it("chưa có cookie thì không gửi Authorization", async () => {
    const fetchFn = mockFetch(problem(401, "UNAUTHENTICATED"));
    await call(GET, "api/v1/me");
    expect(calledRequest(fetchFn).headers.get("authorization")).toBeNull();
  });

  it("giữ nguyên status và body problem+json của backend", async () => {
    mockFetch(problem(401, "UNAUTHENTICATED"));
    const response = await call(GET, "api/v1/me", { headers: { cookie: "eu_access=old" } });

    expect(response.status).toBe(401);
    expect(response.headers.get("content-type")).toContain("application/problem+json");
    expect(await response.json()).toMatchObject({ errorCode: "UNAUTHENTICATED" });
  });

  it.each([
    ["path ngoài danh sách", GET, "GET", "api/v1/users/00000000-0000-0000-0000-000000000000"],
    ["auth phải đi qua /bff/auth", POST, "POST", "api/v1/auth/login"],
    ["đúng path nhưng sai method", DELETE, "DELETE", "api/v1/me"],
    ["path cố vượt thư mục", GET, "GET", "api/v1/me/../users"],
  ] as const)("từ chối %s và không gọi backend", async (_case, handler, method, path) => {
    const fetchFn = mockFetch();
    const response = await call(handler, path, {
      method,
      headers: { cookie: "eu_access=tok", origin: APP },
    });

    expect(response.status).toBe(404);
    expect(response.headers.get("content-type")).toContain("application/problem+json");
    expect(fetchFn).not.toHaveBeenCalled();
  });

  it("request thay đổi dữ liệu từ origin lạ bị từ chối trước khi xét path", async () => {
    const fetchFn = mockFetch();
    const response = await call(POST, "api/v1/me", {
      method: "POST",
      headers: { cookie: "eu_access=tok", origin: "https://evil.example" },
    });

    expect(response.status).toBe(403);
    expect(response.headers.get("content-type")).toContain("application/problem+json");
    expect(fetchFn).not.toHaveBeenCalled();
  });

  it("backend không phản hồi: trả 502 problem+json, không lộ chi tiết hạ tầng", async () => {
    mockFetch(new TypeError("fetch failed: connect ECONNREFUSED backend:8080"));
    const response = await call(GET, "api/v1/me", { headers: { cookie: "eu_access=tok" } });

    expect(response.status).toBe(502);
    expect(response.headers.get("content-type")).toContain("application/problem+json");
    const body = await response.text();
    expect(JSON.parse(body)).toMatchObject({ status: 502, errorCode: "INTERNAL_ERROR" });
    expect(body).not.toMatch(/ECONNREFUSED|backend:8080|tok/);
  });
});
