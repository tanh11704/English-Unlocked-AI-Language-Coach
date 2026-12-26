// @vitest-environment node
import { NextRequest } from "next/server";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { calledRequest, mockFetch } from "@/test/fetchMock";
import { POST } from "./route";

const app = "http://localhost:3000";

function logout(origin = app) {
  return POST(new NextRequest(app + "/bff/auth/logout", {
    method: "POST",
    headers: {
      ...(origin && { origin }),
      cookie: "eu_refresh=current-session",
      "content-type": "application/json",
    },
    body: JSON.stringify({ refreshToken: "another-session" }),
  }));
}

function expectCleared(response: Response) {
  const cookies = response.headers.getSetCookie();
  for (const [name, path] of [["eu_access", "/"], ["eu_refresh", "/bff/auth"]]) {
    const value = cookies.find((item) => item.startsWith(name + "=;"));
    expect(value).toContain("Path=" + path + ";");
    expect(value).toContain("Max-Age=0");
  }
}

describe("Đăng xuất thiết bị hiện tại", () => {
  beforeEach(() => vi.stubEnv("API_URL", "http://backend:8080"));
  afterEach(() => {
    vi.unstubAllGlobals();
    vi.unstubAllEnvs();
  });

  it("thu hồi đúng phiên từ cookie khi access token đã hết hạn", async () => {
    const fn = mockFetch(new Response(null, { status: 204 }));
    const response = await logout();
    expect(fn).toHaveBeenCalledTimes(1);
    const request = calledRequest(fn);
    expect(request.method).toBe("POST");
    expect(request.url).toBe("http://backend:8080/api/v1/auth/logout");
    expect(request.headers.has("authorization")).toBe(false);
    expect(request.headers.get("content-type")).toContain("application/json");
    expect(await request.json()).toEqual({ refreshToken: "current-session" });
    expect(response.status).toBe(204);
    expectCleared(response);
  });

  it("mất kết nối trả 502 problem+json và vẫn xóa cookie cục bộ", async () => {
    mockFetch(new TypeError("offline"));
    const response = await logout();
    expect(response.status).toBe(502);
    expect(response.headers.get("content-type")).toContain("application/problem+json");
    expect(await response.json()).toMatchObject({ status: 502, errorCode: "INTERNAL_ERROR" });
    expectCleared(response);
  });

  it.each(["", "https://other.example"])("không thu hồi hay xóa cookie với Origin '%s'", async (origin) => {
    const fn = mockFetch();
    const response = await logout(origin);
    expect(response.status).toBe(403);
    expect(response.headers.getSetCookie()).toHaveLength(0);
    expect(fn).not.toHaveBeenCalled();
  });
});
