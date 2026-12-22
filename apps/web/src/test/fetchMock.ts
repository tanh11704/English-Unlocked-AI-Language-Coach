import { expect, vi } from "vitest";

export function json(status: number, body: unknown, contentType = "application/json") {
  return new Response(JSON.stringify(body), { status, headers: { "content-type": contentType } });
}

export function problem(status: number, errorCode: string) {
  return json(status, { status, title: "x", errorCode }, "application/problem+json");
}

export function mockFetch(...responses: Array<Response | Error>) {
  const fn = vi.fn<typeof fetch>(async () => {
    const next = responses.shift();
    if (!next) throw new Error("fetch được gọi nhiều hơn dự kiến");
    if (next instanceof Error) throw next;
    return next;
  });
  vi.stubGlobal("fetch", fn);
  return fn;
}

export function calledRequest(fn: ReturnType<typeof mockFetch>, index = 0) {
  expect(fn.mock.calls.length, "số lần gọi fetch").toBeGreaterThan(index);
  const [input, init] = fn.mock.calls[index];
  return new Request(input as RequestInfo, init as RequestInit);
}
