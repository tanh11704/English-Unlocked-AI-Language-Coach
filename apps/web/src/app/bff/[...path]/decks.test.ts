// @vitest-environment node
import { NextRequest } from "next/server";
import { afterEach, expect, it, vi } from "vitest";
import { calledRequest, json, mockFetch } from "@/test/fetchMock";
import { GET } from "./route";

afterEach(() => {
  vi.unstubAllGlobals();
  vi.unstubAllEnvs();
});

it.each(["decks", "decks/fb539af9-6119-41b0-849f-42dd50f39591/cards"])(
  "chuyển GET %s kèm phiên người học đến backend",
  async (resource) => {
    vi.stubEnv("API_URL", "http://backend:8080");
    const path = `api/v1/${resource}`;
    const fetchFn = mockFetch(json(200, []));
    const request = new NextRequest(`http://localhost:3000/bff/${path}`, {
      headers: { cookie: "eu_access=test" },
    });
    const response = await GET(request, { params: Promise.resolve({ path: path.split("/") }) });
    expect(response.status).toBe(200);
    const forwarded = calledRequest(fetchFn);
    expect(forwarded.url).toBe(`http://backend:8080/${path}`);
    expect(forwarded.headers.get("authorization")).toBe("Bearer test");
  },
);
