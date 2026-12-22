import { type NextRequest, NextResponse } from "next/server";
import type { components } from "@/api/schema";
import { backendUrl } from "@/bff/config";
import { bffProblem, callBackend, passThrough, rejectCrossOrigin, setSessionCookies } from "@/bff/http";

type TokenResponse = components["schemas"]["TokenResponse"];

const nonEmpty = (v: unknown): v is string => typeof v === "string" && v.length > 0;

/** Validate TokenResponse theo contract trước khi đặt cookie. */
function parseTokenResponse(body: unknown): TokenResponse | null {
  if (!body || typeof body !== "object") return null;
  const t = body as Record<string, unknown>;
  const ok =
    nonEmpty(t.accessToken) &&
    nonEmpty(t.refreshToken) &&
    t.tokenType === "Bearer" &&
    Number.isInteger(t.expiresIn) &&
    (t.expiresIn as number) > 0;
  return ok ? (t as unknown as TokenResponse) : null;
}

export async function POST(request: NextRequest) {
  const rejected = rejectCrossOrigin(request);
  if (rejected) return rejected;

  let body: string;
  try {
    body = JSON.stringify(await request.json());
  } catch {
    return bffProblem(400, "Body phải là JSON");
  }

  const upstream = await callBackend(`${backendUrl()}/api/v1/auth/login`, {
    method: "POST",
    headers: { "content-type": "application/json", accept: "application/json" },
    body,
  });
  if (!upstream.ok) return passThrough(upstream);

  const tokens = parseTokenResponse(await upstream.json().catch(() => null));
  if (!tokens) return bffProblem(502, "Backend trả token không hợp lệ");

  const response = new NextResponse(null, { status: 204 });
  setSessionCookies(response, tokens);
  return response;
}
