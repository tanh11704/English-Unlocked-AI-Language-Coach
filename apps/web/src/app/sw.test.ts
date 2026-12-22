// @vitest-environment node
import { readFileSync } from "node:fs";
import { fileURLToPath } from "node:url";
import { runInNewContext } from "node:vm";
import { beforeEach, describe, expect, it, vi } from "vitest";

const source = readFileSync(fileURLToPath(new URL("../../public/sw.js", import.meta.url)), "utf8");
const ORIGIN = "https://app.example";

type Listener = (event: Record<string, unknown>) => void;

function loadServiceWorker() {
  const listeners: Record<string, Listener> = {};
  const cache = { match: vi.fn(async () => undefined), put: vi.fn(async () => {}), addAll: vi.fn(async () => {}) };
  const caches = {
    open: vi.fn(async () => cache),
    keys: vi.fn(async () => ["eu-static-old", "eu-static-v1", "other-app"]),
    delete: vi.fn(async () => true),
    match: vi.fn(async () => undefined),
  };
  const fetch = vi.fn(async () => new Response("ok", { status: 200 }));
  const self = {
    location: { origin: ORIGIN },
    addEventListener: (type: string, fn: Listener) => (listeners[type] = fn),
    skipWaiting: vi.fn(),
    clients: { claim: vi.fn() },
  };
  runInNewContext(source, { self, caches, fetch, Response, Request, URL, console });
  const on = (type: string): Listener => {
    expect(listeners[type], `listener ${type}`).toBeTypeOf("function");
    return listeners[type];
  };
  return { listeners, on, caches, cache, fetch };
}

function fetchEvent(url: string, init: { method?: string; mode?: RequestMode } = {}) {
  const request = { url: new URL(url, ORIGIN).href, method: init.method ?? "GET", mode: init.mode ?? "cors" };
  const respondWith = vi.fn();
  return { event: { request, respondWith, waitUntil: vi.fn() }, respondWith };
}

describe("service worker", () => {
  let sw: ReturnType<typeof loadServiceWorker>;
  beforeEach(() => {
    sw = loadServiceWorker();
  });

  it("đăng ký install, activate và fetch", () => {
    expect(Object.keys(sw.listeners).sort()).toEqual(["activate", "fetch", "install"]);
  });

  it.each([
    ["GET /bff/api/v1/me", "/bff/api/v1/me", "GET"],
    ["POST /bff/auth/login", "/bff/auth/login", "POST"],
    ["POST /bff/auth/logout", "/bff/auth/logout", "POST"],
  ])("không đụng tới %s: để trình duyệt gọi mạng trực tiếp, không cache", (_case, path, method) => {
    const { event, respondWith } = fetchEvent(path, { method });
    sw.on("fetch")(event);
    expect(respondWith).not.toHaveBeenCalled();
    expect(sw.caches.open).not.toHaveBeenCalled();
  });

  it("không cache trang HTML vì nội dung gắn với phiên đăng nhập", () => {
    const { event, respondWith } = fetchEvent("/learn", { mode: "navigate" });
    sw.on("fetch")(event);
    expect(respondWith).not.toHaveBeenCalled();
  });

  it("không đụng tới request khác origin", () => {
    const { event, respondWith } = fetchEvent("https://cdn.other.example/x.js");
    sw.on("fetch")(event);
    expect(respondWith).not.toHaveBeenCalled();
  });

  it("asset tĩnh có hash của Next được cache-first", async () => {
    const { event, respondWith } = fetchEvent("/_next/static/chunks/app-123.js");
    sw.on("fetch")(event);

    expect(respondWith).toHaveBeenCalledTimes(1);
    const response = await (respondWith.mock.calls[0][0] as Promise<Response>);
    expect(response.status).toBe(200);
    expect(sw.cache.put).toHaveBeenCalled();
  });

  it("activate xóa cache cũ của app, giữ cache hiện tại và cache của app khác", async () => {
    const waitUntil = vi.fn();
    sw.on("activate")({ waitUntil });
    await waitUntil.mock.calls[0][0];

    expect(sw.caches.delete).toHaveBeenCalledWith("eu-static-old");
    expect(sw.caches.delete).not.toHaveBeenCalledWith("eu-static-v1");
    expect(sw.caches.delete).not.toHaveBeenCalledWith("other-app");
  });
});
