// @vitest-environment node
import { NextRequest } from "next/server";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { calledRequest, json, mockFetch, problem } from "@/test/fetchMock";
import { POST as login } from "./login/route";
import { POST as logout } from "./logout/route";

const APP = "http://localhost:3000";
const tokens = { accessToken: "acc-1", refreshToken: "ref-1", tokenType: "Bearer", expiresIn: 900 };
const credentials = { email: "an@example.com", password: "mat-khau-dai" };

function post(path: string, body?: unknown, headers: Record<string, string> = { origin: APP }) {
  return new NextRequest(`${APP}${path}`, {
    method: "POST",
    headers: { "content-type": "application/json", ...headers },
    body: body === undefined ? undefined : JSON.stringify(body),
  });
}

function cookie(response: Response, name: string) {
  const found = response.headers.getSetCookie().find((c) => c.startsWith(`${name}=`));
  expect(found, `Set-Cookie ${name}`).toBeDefined();
  return found ?? "";
}

describe("POST /bff/auth/login", () => {
  beforeEach(() => vi.stubEnv("API_URL", "http://backend:8080"));
  afterEach(() => {
    vi.unstubAllEnvs();
    vi.unstubAllGlobals();
  });

  it("gọi /api/v1/auth/login và cất token vào cookie httpOnly, không trả token cho JS", async () => {
    const fetchFn = mockFetch(json(200, tokens));
    const response = await login(post("/bff/auth/login", credentials));

    const forwarded = calledRequest(fetchFn);
    expect(forwarded.url).toBe("http://backend:8080/api/v1/auth/login");
    expect(forwarded.method).toBe("POST");
    expect(await forwarded.json()).toEqual(credentials);

    expect(response.status).toBe(204);
    expect(await response.text()).toBe("");

    const access = cookie(response, "eu_access");
    expect(access).toMatch(/^eu_access=acc-1;/);
    expect(access).toMatch(/HttpOnly/i);
    expect(access).toMatch(/SameSite=Lax/i);
    expect(access).toMatch(/Path=\/(;|$)/);
    expect(access).toMatch(/Max-Age=900/);
    expect(access).not.toMatch(/Secure/i);

    const refresh = cookie(response, "eu_refresh");
    expect(refresh).toMatch(/^eu_refresh=ref-1;/);
    expect(refresh).toMatch(/HttpOnly/i);
    expect(refresh).toMatch(/Path=\/bff\/auth/);
    expect(refresh).toMatch(/Max-Age=2592000/);
  });

  it("chạy production thì cookie có Secure", async () => {
    vi.stubEnv("NODE_ENV", "production");
    mockFetch(json(200, tokens));
    const response = await login(post("/bff/auth/login", credentials));
    expect(cookie(response, "eu_access")).toMatch(/Secure/i);
    expect(cookie(response, "eu_refresh")).toMatch(/Secure/i);
  });

  it("sai thông tin: chuyển nguyên 401 problem+json, không đặt cookie", async () => {
    mockFetch(problem(401, "IDENTITY_INVALID_CREDENTIALS"));
    const response = await login(post("/bff/auth/login", credentials));

    expect(response.status).toBe(401);
    expect(response.headers.get("content-type")).toContain("application/problem+json");
    expect(await response.json()).toMatchObject({ errorCode: "IDENTITY_INVALID_CREDENTIALS" });
    expect(response.headers.getSetCookie()).toEqual([]);
  });

  it.each([
    ["origin lạ", { origin: "https://evil.example" }],
    ["thiếu Origin", {} as Record<string, string>],
  ])("từ chối %s, không gọi backend", async (_case, headers) => {
    const fetchFn = mockFetch();
    const response = await login(post("/bff/auth/login", credentials, headers));

    expect(response.status).toBe(403);
    expect(response.headers.get("content-type")).toContain("application/problem+json");
    expect(fetchFn).not.toHaveBeenCalled();
  });

  it("backend không phản hồi: trả 502 problem+json, không đặt cookie, không lộ chi tiết", async () => {
    mockFetch(new TypeError("fetch failed: connect ECONNREFUSED backend:8080"));
    const response = await login(post("/bff/auth/login", credentials));

    expect(response.status).toBe(502);
    expect(response.headers.get("content-type")).toContain("application/problem+json");
    const body = await response.text();
    expect(JSON.parse(body)).toMatchObject({ status: 502, errorCode: "INTERNAL_ERROR" });
    expect(body).not.toMatch(/ECONNREFUSED|backend:8080|mat-khau-dai/);
    expect(response.headers.getSetCookie()).toEqual([]);
  });

  it.each([
    ["body không phải JSON", new Response("<html>oops</html>", { status: 200, headers: { "content-type": "text/html" } })],
    ["thiếu accessToken", json(200, { ...tokens, accessToken: undefined })],
    ["accessToken rỗng", json(200, { ...tokens, accessToken: "" })],
    ["thiếu refreshToken", json(200, { ...tokens, refreshToken: undefined })],
    ["tokenType không phải Bearer", json(200, { ...tokens, tokenType: "Basic" })],
    ["expiresIn không phải số dương", json(200, { ...tokens, expiresIn: "900" })],
  ])("backend trả 200 nhưng %s: 502 problem+json, không đặt cookie", async (_case, upstream) => {
    mockFetch(upstream);
    const response = await login(post("/bff/auth/login", credentials));

    expect(response.status).toBe(502);
    expect(response.headers.get("content-type")).toContain("application/problem+json");
    expect(await response.json()).toMatchObject({ status: 502, errorCode: "INTERNAL_ERROR" });
    expect(response.headers.getSetCookie()).toEqual([]);
  });
});

describe("POST /bff/auth/logout", () => {
  afterEach(() => vi.unstubAllGlobals());

  it("xóa cả hai cookie (refresh token vẫn còn hạn ở backend cho tới AC3 của EUALC-24)", async () => {
    const fetchFn = mockFetch();
    const response = await logout(post("/bff/auth/logout"));

    expect(response.status).toBe(204);
    expect(cookie(response, "eu_access")).toMatch(/Max-Age=0/);
    expect(cookie(response, "eu_refresh")).toMatch(/Path=\/bff\/auth/);
    expect(cookie(response, "eu_refresh")).toMatch(/Max-Age=0/);
    expect(fetchFn).not.toHaveBeenCalled();
  });

  it("từ chối origin lạ", async () => {
    const response = await logout(post("/bff/auth/logout", undefined, { origin: "https://evil.example" }));
    expect(response.status).toBe(403);
    expect(response.headers.getSetCookie()).toEqual([]);
  });
});
