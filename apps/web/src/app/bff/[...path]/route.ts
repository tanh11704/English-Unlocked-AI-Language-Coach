import type { NextRequest } from "next/server";
import { ACCESS_COOKIE, backendUrl } from "@/bff/config";
import { LOCALE_COOKIE } from "@/i18n/locales";
import { resolveLocale } from "@/i18n/resolveLocale";
import { bffProblem, callBackend, passThrough, rejectCrossOrigin } from "@/bff/http";
import { refreshSession } from "@/bff/refresh";

type Context = { params: Promise<{ path: string[] }> };

// Chỉ các endpoint web thật sự dùng. Auth đi qua /bff/auth để BFF giữ token.
const ALLOWED = new Set([
  "GET api/v1/reviews/due",
  "POST api/v1/reviews",
  "GET api/v1/me",
  "GET api/v1/me/interests",
  "PUT api/v1/me/interests",
  "GET api/v1/me/review-settings",
  "PUT api/v1/me/review-settings",
  "GET api/v1/me/learner-profile",
  "PUT api/v1/me/learner-profile",
  "POST auth/refresh",
]);

const id = "[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}";
const collection = new RegExp(`^api/v1/decks(?:/${id}/cards)?$`, "i");
const item = new RegExp(`^api/v1/decks/${id}(?:/cards/${id})?$`, "i");

function vocabularyPath(method: string, path: string) {
  return (["GET", "POST"].includes(method) && collection.test(path)) ||
    (["GET", "PUT", "DELETE"].includes(method) && item.test(path));
}

async function proxy(request: NextRequest, { params }: Context): Promise<Response> {
  const rejected = rejectCrossOrigin(request);
  if (rejected) return rejected;

  const path = (await params).path.join("/");
  if (!ALLOWED.has(`${request.method} ${path}`) && !vocabularyPath(request.method, path)) {
    return bffProblem(404, "Không có endpoint này");
  }

  if (path === "auth/refresh") return refreshSession(request);

  const headers = new Headers({ accept: "application/json" });
  const token = request.cookies.get(ACCESS_COOKIE)?.value;
  if (token) headers.set("authorization", `Bearer ${token}`);
  // Locale của app (D4), không phải ngôn ngữ trình duyệt, để thông báo từ backend khớp giao diện.
  headers.set("accept-language", resolveLocale(request.cookies.get(LOCALE_COOKIE)?.value));

  const hasBody = request.method !== "GET" && request.method !== "HEAD";
  if (hasBody) headers.set("content-type", request.headers.get("content-type") ?? "application/json");

  const upstream = await callBackend(`${backendUrl()}/${path}${request.nextUrl.search}`, {
    method: request.method,
    headers,
    body: hasBody ? await request.text() : undefined,
  });
  return passThrough(upstream);
}

export const GET = proxy;
export const POST = proxy;
export const PUT = proxy;
export const PATCH = proxy;
export const DELETE = proxy;
