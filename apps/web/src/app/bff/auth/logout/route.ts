import { type NextRequest, NextResponse } from "next/server";
import { SESSION_CLEARED_HEADER } from "@/api/logout";
import { sendRefreshToken } from "@/bff/refresh";
import { REFRESH_COOKIE } from "@/bff/config";
import { bffProblem, clearSessionCookies, rejectCrossOrigin } from "@/bff/http";

export async function POST(request: NextRequest) {
  const rejected = rejectCrossOrigin(request);
  if (rejected) return rejected;

  const refreshToken = request.cookies.get(REFRESH_COOKIE)?.value;
  const upstream = refreshToken ? await sendRefreshToken("logout", refreshToken) : null;
  const response = upstream && upstream.status !== 204
    ? bffProblem(502, "Không thể xác nhận thu hồi phiên")
    : new NextResponse(null, { status: 204 });
  clearSessionCookies(response);
  response.headers.set(SESSION_CLEARED_HEADER, "1");
  return response;
}
