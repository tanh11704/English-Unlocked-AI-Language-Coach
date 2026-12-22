import { type NextRequest, NextResponse } from "next/server";
import { ACCESS_COOKIE, REFRESH_COOKIE, REFRESH_COOKIE_PATH, REFRESH_MAX_AGE_SECONDS } from "./config";

const SAFE_METHODS = new Set(["GET", "HEAD", "OPTIONS"]);

/** Lỗi do chính BFF trả, dùng mã có sẵn trong contract. */
export function bffProblem(status: 400 | 403 | 404, title: string): Response {
  return Response.json(
    { type: "about:blank", title, status, errorCode: "INVALID_REQUEST" },
    { status, headers: { "content-type": "application/problem+json" } },
  );
}

/** Request thay đổi dữ liệu phải có Origin trùng origin của app (chống CSRF). */
export function rejectCrossOrigin(request: NextRequest): Response | null {
  if (SAFE_METHODS.has(request.method)) return null;
  const allowed = process.env.APP_ORIGIN ?? request.nextUrl.origin;
  return request.headers.get("origin") === allowed ? null : bffProblem(403, "Origin không được phép");
}

/** Chuyển nguyên status, body và content-type của backend, không kèm Set-Cookie. */
export function passThrough(upstream: Response): Response {
  const headers = new Headers();
  const contentType = upstream.headers.get("content-type");
  if (contentType) headers.set("content-type", contentType);
  return new Response(upstream.body, { status: upstream.status, headers });
}

function secure() {
  return process.env.NODE_ENV === "production";
}

export function setSessionCookies(
  response: NextResponse,
  tokens: { accessToken: string; refreshToken: string; expiresIn: number },
) {
  const base = { httpOnly: true, sameSite: "lax" as const, secure: secure() };
  response.cookies.set(ACCESS_COOKIE, tokens.accessToken, { ...base, path: "/", maxAge: tokens.expiresIn });
  response.cookies.set(REFRESH_COOKIE, tokens.refreshToken, {
    ...base,
    path: REFRESH_COOKIE_PATH,
    maxAge: REFRESH_MAX_AGE_SECONDS,
  });
}

export function clearSessionCookies(response: NextResponse) {
  const base = { httpOnly: true, sameSite: "lax" as const, secure: secure(), maxAge: 0 };
  response.cookies.set(ACCESS_COOKIE, "", { ...base, path: "/" });
  response.cookies.set(REFRESH_COOKIE, "", { ...base, path: REFRESH_COOKIE_PATH });
}
