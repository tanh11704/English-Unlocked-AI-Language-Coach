// @vitest-environment node
import { NextRequest } from "next/server";
import { afterEach, expect, it, vi } from "vitest";
import { calledRequest, json, mockFetch } from "@/test/fetchMock";
import { GET, PUT } from "./route";

afterEach(() => {
  vi.unstubAllGlobals();
  vi.unstubAllEnvs();
});

it.each(["GET", "PUT"])("proxies %s interests for the current learner", async (method) => {
  vi.stubEnv("API_URL", "http://backend:8080");
  const origin = "http://localhost:3000";
  const path = "api/v1/me/interests";
  const body = method === "PUT" ? JSON.stringify({ tags: [], customText: "Nuôi mèo" }) : undefined;
  const fetchFn = mockFetch(body ? json(200, {}) : new Response(null, { status: 204 }));
  const request = new NextRequest(`${origin}/bff/${path}`, {
    method, body, headers: { origin, cookie: "eu_access=test", "content-type": "application/json" },
  });
  const response = await (body ? PUT : GET)(request, { params: Promise.resolve({ path: path.split("/") }) });
  expect(response.status).toBe(body ? 200 : 204);
  const forwarded = calledRequest(fetchFn);
  expect(forwarded.url).toBe(`http://backend:8080/${path}`);
  expect(forwarded.headers.get("authorization")).toBe("Bearer test");
  expect(await forwarded.text()).toBe(body ?? "");
});
