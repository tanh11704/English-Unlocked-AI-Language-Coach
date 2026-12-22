export const ACCESS_COOKIE = "eu_access";
export const REFRESH_COOKIE = "eu_refresh";
export const REFRESH_COOKIE_PATH = "/bff/auth";
// Hạn trượt của refresh token theo EUALC-24 (30 ngày).
export const REFRESH_MAX_AGE_SECONDS = 60 * 60 * 24 * 30;

export function backendUrl(): string {
  return process.env.API_URL ?? "http://localhost:8080";
}
