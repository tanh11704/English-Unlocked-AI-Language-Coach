import type { NextRequest } from "next/server";
import { ACCESS_COOKIE, backendUrl } from "@/bff/config";
import { bffProblem, passThrough, rejectCrossOrigin } from "@/bff/http";

type Context = { params: Promise<{ path: string[] }> };

// Chỉ các endpoint web thật sự dùng. Auth đi qua /bff/auth để BFF giữ token.
const ALLOWED = new Set(["GET api/v1/me"]);

async function proxy(request: NextRequest, { params }: Context): Promise<Response> {
  const rejected = rejectCrossOrigin(request);
  if (rejected) return rejected;

  const path = (await params).path.join("/");
  if (!ALLOWED.has(`${request.method} ${path}`)) return bffProblem(404, "Không có endpoint này");

  const headers = new Headers({ accept: "application/json" });
  const token = request.cookies.get(ACCESS_COOKIE)?.value;
  if (token) headers.set("authorization", `Bearer ${token}`);
  const language = request.headers.get("accept-language");
  if (language) headers.set("accept-language", language);

  const hasBody = request.method !== "GET" && request.method !== "HEAD";
  if (hasBody) headers.set("content-type", request.headers.get("content-type") ?? "application/json");

  const upstream = await fetch(`${backendUrl()}/${path}${request.nextUrl.search}`, {
    method: request.method,
    headers,
    body: hasBody ? await request.text() : undefined,
    cache: "no-store",
  });
  return passThrough(upstream);
}

export const GET = proxy;
export const POST = proxy;
export const PUT = proxy;
export const PATCH = proxy;
export const DELETE = proxy;
