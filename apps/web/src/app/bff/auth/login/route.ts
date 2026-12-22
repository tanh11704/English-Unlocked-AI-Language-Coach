import { type NextRequest, NextResponse } from "next/server";
import type { components } from "@/api/schema";
import { backendUrl } from "@/bff/config";
import { bffProblem, passThrough, rejectCrossOrigin, setSessionCookies } from "@/bff/http";

type TokenResponse = components["schemas"]["TokenResponse"];

export async function POST(request: NextRequest) {
  const rejected = rejectCrossOrigin(request);
  if (rejected) return rejected;

  let body: string;
  try {
    body = JSON.stringify(await request.json());
  } catch {
    return bffProblem(400, "Body phải là JSON");
  }

  const upstream = await fetch(`${backendUrl()}/api/v1/auth/login`, {
    method: "POST",
    headers: { "content-type": "application/json", accept: "application/json" },
    body,
    cache: "no-store",
  });
  if (!upstream.ok) return passThrough(upstream);

  const tokens = (await upstream.json()) as TokenResponse;
  const response = new NextResponse(null, { status: 204 });
  setSessionCookies(response, tokens);
  return response;
}
