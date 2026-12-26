import { type NextRequest, NextResponse } from "next/server";
import { ACCESS_COOKIE } from "@/bff/config";

const PUBLIC_PATHS = ["/login"];

export function middleware(request: NextRequest) {
  const { pathname, search } = request.nextUrl;
  const isPublic = PUBLIC_PATHS.some((p) => pathname === p || pathname.startsWith(`${p}/`));
  if (isPublic || request.cookies.has(ACCESS_COOKIE)) return NextResponse.next();

  // Chỉ điều hướng HTML và Next.js mới chạy được bước POST cùng origin.
  const page = request.headers.get("accept")?.includes("text/html") || request.headers.has("rsc");
  const destination = new URL("/login", request.url);
  destination.searchParams.set("next", `${pathname}${search}`);
  if (!page) return NextResponse.redirect(destination);
  destination.searchParams.set("restore", "1");
  return NextResponse.rewrite(destination);
}

export const config = {
  // Bỏ qua BFF, tài nguyên tĩnh của Next và các file PWA.
  matcher: ["/((?!bff/|_next/|favicon.ico|manifest.webmanifest|sw.js|icons/).*)"],
};
