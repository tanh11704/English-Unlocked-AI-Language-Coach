import { type NextRequest, NextResponse } from "next/server";
import { ACCESS_COOKIE } from "@/bff/config";

const PUBLIC_PATHS = ["/login"];

export function middleware(request: NextRequest) {
  const { pathname, search } = request.nextUrl;
  const isPublic = PUBLIC_PATHS.some((p) => pathname === p || pathname.startsWith(`${p}/`));
  if (isPublic || request.cookies.has(ACCESS_COOKIE)) return NextResponse.next();

  const login = new URL("/login", request.url);
  login.searchParams.set("next", `${pathname}${search}`);
  return NextResponse.redirect(login);
}

export const config = {
  // Bỏ qua BFF, tài nguyên tĩnh của Next và các file PWA.
  matcher: ["/((?!bff/|_next/|favicon.ico|manifest.webmanifest|sw.js|icons/).*)"],
};
