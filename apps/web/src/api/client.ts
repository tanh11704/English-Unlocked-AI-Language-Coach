import createClient from "openapi-fetch";
import type { paths } from "./schema";

/** URL tuyệt đối tới BFF cùng origin. Trình duyệt không gọi thẳng backend. */
export function bffUrl(path = ""): string {
  return `${globalThis.location?.origin ?? ""}/bff${path}`;
}

// Mỗi nhóm request giữ chung kết quả refresh, kể cả khi một 401 về muộn.
type SessionAttempt = { refresh?: Promise<boolean> };
let current: SessionAttempt = {};

async function rotate(): Promise<boolean> {
  const response = await fetch(bffUrl("/auth/refresh"), { method: "POST" });
  return response.status === 204;
}

const sessionLock = "eu-session-refresh";

export async function logoutSession() {
  const logout = () => fetch(bffUrl("/auth/logout"), { method: "POST" });
  // Đợi Set-Cookie từ refresh trước khi thu hồi và xóa cookie của phiên.
  if (navigator.locks) return navigator.locks.request(sessionLock, logout);
  await current.refresh;
  return logout();
}

async function renew(): Promise<boolean> {
  // Các tab dùng chung cookie. Nếu tab khác đang xoay token, đợi rồi kiểm tra phiên.
  if (!navigator.locks) return rotate();
  return navigator.locks.request(sessionLock, { ifAvailable: true }, (lock) => {
    if (lock) return rotate();
    return navigator.locks.request(sessionLock, async () => {
      const response = await fetch(bffUrl("/api/v1/me"), { cache: "no-store" });
      return response.ok;
    });
  });
}

export function refreshSession(attempt = current): Promise<boolean> {
  attempt.refresh ??= renew()
    .catch(() => false)
    .finally(() => {
      current = {};
    });
  return attempt.refresh;
}

async function fetchWithSession(request: Request) {
  const attempt = current;
  const retry = request.clone();
  const response = await fetch(request);
  if (response.status !== 401 || !(await refreshSession(attempt))) return response;
  return fetch(retry);
}

export const api = createClient<paths>({
  baseUrl: bffUrl(),
  fetch: fetchWithSession,
});
