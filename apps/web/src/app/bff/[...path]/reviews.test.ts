// @vitest-environment node
import { NextRequest } from "next/server";
import { afterEach, expect, it, vi } from "vitest";
import { calledRequest, json, mockFetch } from "@/test/fetchMock";
import { GET, POST } from "./route";

afterEach(() => {
  vi.unstubAllGlobals();
  vi.unstubAllEnvs();
});

const origin = "http://localhost:3000";
const input = {
  cardId: "16898b66-d7e4-40c9-9088-3679aab57e95",
  clientReviewId: "fb539af9-6119-41b0-849f-42dd50f39591",
  rating: "GOOD",
};

for (const [method, resource] of [["GET", "reviews/due"], ["POST", "reviews"]] as const) {
  it(`${method} ${resource} dùng phiên người học`, async () => {
    vi.stubEnv("API_URL", "http://backend:8080");
    const path = `api/v1/${resource}`;
    const fetchFn = mockFetch(json(200, method === "GET" ? [] : {}));
    const send = (source: string) => {
      const request = new NextRequest(`${origin}/bff/${path}`, {
        method, body: method === "POST" ? JSON.stringify(input) : undefined,
        headers: { origin: source, cookie: "eu_access=test", "content-type": "application/json" },
      });
      return (method === "GET" ? GET : POST)(request, { params: Promise.resolve({ path: path.split("/") }) });
    };
    expect((await send(origin)).status).toBe(200);
    const forwarded = calledRequest(fetchFn);
    expect(forwarded.url).toBe(`http://backend:8080/${path}`);
    expect(forwarded.method).toBe(method);
    expect(forwarded.headers.get("authorization")).toBe("Bearer test");
    if (method === "POST") {
      expect(await forwarded.json()).toEqual(input);
      expect((await send("https://other.example")).status).toBe(403);
    }
    expect(fetchFn).toHaveBeenCalledTimes(1);
  });
}
