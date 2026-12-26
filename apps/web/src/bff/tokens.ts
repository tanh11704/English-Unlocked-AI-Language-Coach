import type { components } from "@/api/schema";

type TokenResponse = components["schemas"]["TokenResponse"];

const nonEmpty = (v: unknown): v is string => typeof v === "string" && v.length > 0;

/** Validate TokenResponse theo contract trước khi đặt cookie. */
export function parseTokenResponse(body: unknown): TokenResponse | null {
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
