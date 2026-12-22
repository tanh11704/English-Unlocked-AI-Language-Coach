export class ApiError extends Error {
  constructor(
    readonly status: number,
    readonly errorCode?: string,
  ) {
    super(`HTTP ${status}${errorCode ? ` ${errorCode}` : ""}`);
  }
}

/** Key trong namespace `errors` của messages. Không bao giờ hiện mã lỗi thô cho người học. */
export function errorMessageKey(error: unknown): "sessionExpired" | "network" | "generic" {
  if (error instanceof ApiError) return error.status === 401 ? "sessionExpired" : "generic";
  return error instanceof TypeError ? "network" : "generic";
}
