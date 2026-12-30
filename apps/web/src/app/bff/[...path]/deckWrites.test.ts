// @vitest-environment node
import { NextRequest } from "next/server";
import { afterEach, expect, it, vi } from "vitest";
import { calledRequest, json, mockFetch } from "@/test/fetchMock";
import { DELETE, GET, PATCH, POST, PUT } from "./route";

const origin = "http://localhost:3000";
const id = "019b5f1e-0a90-749e-9ee7-b134d52c0d00";
const deck = `decks/${id}`;
const cards = `${deck}/cards`;
const handlers = { DELETE, GET, POST, PUT, PATCH };

afterEach(() => {
  vi.unstubAllGlobals();
  vi.unstubAllEnvs();
});

async function send(method: keyof typeof handlers, resource: string, source = origin) {
  vi.stubEnv("API_URL", "http://backend:8080");
  const path = `api/v1/${resource}`;
  const request = new NextRequest(`${origin}/bff/${path}`, {
    method, body: method === "POST" || method === "PUT" ? "{}" : undefined,
    headers: { origin: source, cookie: "eu_access=test", "content-type": "application/json" },
  });
  return handlers[method](request, { params: Promise.resolve({ path: path.split("/") }) });
}

for (const list of ["decks", cards]) {
  it.each(["POST", "PUT", "DELETE"] as const)("chuyển %s cho " + list, async (method) => {
    const path = method === "POST" ? list : `${list}/${id}`;
    const fetchFn = mockFetch(method === "DELETE" ? new Response(null, { status: 204 }) : json(200, {}));
    expect((await send(method, path)).ok).toBe(true);
    const forwarded = calledRequest(fetchFn);
    expect(forwarded.url).toBe(`http://backend:8080/api/v1/${path}`);
    expect(forwarded.method).toBe(method);
    expect(forwarded.headers.get("authorization")).toBe("Bearer test");
    expect((await send(method, path, "https://other.example")).status).toBe(403);
    expect(fetchFn).toHaveBeenCalledTimes(1);
  });
}

it("từ chối đường dẫn và phương thức ngoài contract", async () => {
  const fetchFn = mockFetch();
  expect((await send("DELETE", cards)).status).toBe(404);
  expect((await send("POST", deck)).status).toBe(404);
  expect((await send("PATCH", deck)).status).toBe(404);
  expect((await send("GET", "decks/not-an-id/cards")).status).toBe(404);
  expect((await send("GET", `${cards}/${id}/state`)).status).toBe(404);
  expect(fetchFn).not.toHaveBeenCalled();
});
