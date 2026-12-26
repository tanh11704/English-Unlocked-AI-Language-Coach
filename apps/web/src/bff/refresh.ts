import { type NextRequest, NextResponse } from "next/server";
import type { components } from "@/api/schema";
import { backendUrl, REFRESH_COOKIE } from "./config";
import { bffProblem, callBackend, clearSessionCookies, setSessionCookies } from "./http";
import { parseTokenResponse } from "./tokens";

export function sendRefreshToken(action: "refresh" | "logout", refreshToken: string) {
  return callBackend(`${backendUrl()}/api/v1/auth/${action}`, {
    method: "POST",
    headers: { "content-type": "application/json", accept: "application/json" },
    redirect: "error",
    body: JSON.stringify({ refreshToken } satisfies components["schemas"]["RefreshRequest"]),
  });
}

function failure(status: 401 | 502) {
  const response = bffProblem(status, status === 401 ? "Phiên đăng nhập không hợp lệ" : "Không thể làm mới phiên");
  clearSessionCookies(response);
  return response;
}

export async function refreshSession(request: NextRequest) {
  const refreshToken = request.cookies.get(REFRESH_COOKIE)?.value;
  if (!refreshToken || refreshToken.length > 512) return failure(401);

  const upstream = await sendRefreshToken("refresh", refreshToken);
  if (upstream.status === 401) return failure(401);
  if (upstream.status !== 200) return failure(502);

  const tokens = parseTokenResponse(await upstream.json().catch(() => null));
  if (!tokens) return failure(502);

  const response = new NextResponse(null, { status: 204 });
  setSessionCookies(response, tokens);
  return response;
}
