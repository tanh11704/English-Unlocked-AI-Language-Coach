// @vitest-environment node
import { NextRequest } from "next/server";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { calledRequest, json, mockFetch, problem } from "@/test/fetchMock";
import { POST } from "./route";

const app = "http://localhost:3000";
const tokens = { accessToken: "new-access", refreshToken: "new-refresh", tokenType: "Bearer", expiresIn: 900 };

function post({ origin = app, cookie = "eu_access=old; eu_refresh=original", path = "auth/refresh" } = {}) {
  const request = new NextRequest(`${app}/bff/${path}`, {
    method: "POST",
    headers: { ...(origin && { origin }), cookie, "content-type": "application/json" },
    body: JSON.stringify({ refreshToken: "from-body" }),
  });
  return POST(request, { params: Promise.resolve({ path: path.split("/") }) });
}

async function expectFailure(response: Response, status: number, errorCode: string) {
  expect(response.status).toBe(status);
  expect(response.headers.get("content-type")).toContain("application/problem+json");
  expect(await response.json()).toMatchObject({ status, errorCode });
  const cookies = response.headers.getSetCookie();
  for (const [name, path] of [["eu_access", "/"], ["eu_refresh", "/bff/auth"]]) {
    const value = cookies.find((item) => item.startsWith(name + "=;"));
    expect(value).toContain("Path=" + path + ";");
    expect(value).toContain("Max-Age=0");
  }
}

describe("POST /bff/auth/refresh", () => {
  beforeEach(() => vi.stubEnv("API_URL", "http://backend:8080"));
  afterEach(() => {
    vi.unstubAllEnvs();
    vi.unstubAllGlobals();
  });

  it("chỉ gửi refreshToken từ cookie đến backend, không gửi JWT", async () => {
    const fetchFn = mockFetch(json(200, tokens));
    await post();
    const request = calledRequest(fetchFn);
    expect(fetchFn).toHaveBeenCalledTimes(1);
    expect(request.url).toBe("http://backend:8080/api/v1/auth/refresh");
    expect(request.method).toBe("POST");
    expect(request.headers.get("content-type")).toContain("application/json");
    expect(request.headers.has("authorization")).toBe(false);
    expect(await request.json()).toEqual({ refreshToken: "original" });
  });

  it("xoay cả hai cookie httpOnly và không trả token trong body", async () => {
    mockFetch(json(200, tokens));
    const response = await post();
    expect(response.status).toBe(204);
    expect(await response.text()).toBe("");
    const cookies = response.headers.getSetCookie();
    expect(cookies).toHaveLength(2);
    for (const [pair, path, age] of [
      ["eu_access=new-access", "/", 900],
      ["eu_refresh=new-refresh", "/bff/auth", 2592000],
    ] as const) {
      const cookie = cookies.find((item) => item.startsWith(pair + ";"));
      expect(cookie).toContain("Path=" + path + ";");
      expect(cookie).toContain("Max-Age=" + age);
      expect(cookie).toMatch(/HttpOnly/i);
      expect(cookie).toMatch(/SameSite=Lax/i);
    }
  });

  it("thiếu cookie thì trả 401 và xóa phiên dù body có token", async () => {
    const fetchFn = mockFetch();
    await expectFailure(await post({ cookie: "eu_access=old" }), 401, "UNAUTHENTICATED");
    expect(fetchFn).not.toHaveBeenCalled();
  });

  it("backend từ chối token thì trả 401 và xóa phiên", async () => {
    mockFetch(problem(401, "UNAUTHENTICATED"));
    await expectFailure(await post(), 401, "UNAUTHENTICATED");
  });

  it("mất kết nối thì trả 502 và xóa phiên", async () => {
    mockFetch(new TypeError("offline"));
    await expectFailure(await post(), 502, "INTERNAL_ERROR");
  });

  it("cặp token không hợp lệ thì trả 502 và xóa phiên", async () => {
    mockFetch(json(200, { ...tokens, refreshToken: "" }));
    await expectFailure(await post(), 502, "INTERNAL_ERROR");
  });

  it.each(["", "https://other.example"])("chặn Origin '%s' trước khi đổi cookie", async (origin) => {
    const fetchFn = mockFetch();
    const response = await post({ origin });
    expect(response.status).toBe(403);
    expect(response.headers.getSetCookie()).toHaveLength(0);
    expect(fetchFn).not.toHaveBeenCalled();
  });

  it("không mở proxy trực tiếp đến api/v1/auth/refresh", async () => {
    const fetchFn = mockFetch();
    expect((await post({ path: "api/v1/auth/refresh" })).status).toBe(404);
    expect(fetchFn).not.toHaveBeenCalled();
  });
});
