// @vitest-environment node
import { NextRequest } from "next/server";
import { afterEach, expect, it, vi } from "vitest";
import { calledRequest, json, mockFetch } from "@/test/fetchMock";
import { GET, PUT } from "./route";

afterEach(() => {
  vi.unstubAllGlobals();
  vi.unstubAllEnvs();
});

it.each(["GET", "PUT"])("%s review-settings dùng phiên của người học", async (method) => {
  vi.stubEnv("API_URL", "http://backend:8080");
  const path = "api/v1/me/review-settings";
  const origin = "http://localhost:3000";
  const body = method === "PUT" ? JSON.stringify({ desiredRetention: 0.97 }) : undefined;
  const fetchFn = mockFetch(json(200, { desiredRetention: 0.97 }));
  const send = (source: string) => {
    const request = new NextRequest(`${origin}/bff/${path}`, {
      method, body, headers: { origin: source, cookie: "eu_access=test", "content-type": "application/json" },
    });
    return (method === "PUT" ? PUT : GET)(request, { params: Promise.resolve({ path: path.split("/") }) });
  };
  const response = await send(origin);
  expect(response.status).toBe(200);
  expect(await response.json()).toEqual({ desiredRetention: 0.97 });
  const forwarded = calledRequest(fetchFn);
  expect(forwarded.url).toBe(`http://backend:8080/${path}`);
  expect(forwarded.method).toBe(method);
  expect(forwarded.headers.get("authorization")).toBe("Bearer test");
  expect(await forwarded.text()).toBe(body ?? "");
  if (method === "PUT") expect((await send("https://other.example")).status).toBe(403);
  expect(fetchFn).toHaveBeenCalledTimes(1);
});
