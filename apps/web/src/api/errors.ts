export class ApiError extends Error {
  constructor(
    readonly status: number,
    readonly errorCode?: string,
  ) {
    super(`HTTP ${status}${errorCode ? ` ${errorCode}` : ""}`);
  }
}

/** 502/503: BFF hoặc backend tạm không truy cập được, người học nên thử lại sau. */
export function isUnavailableStatus(status: number): boolean {
  return status === 502 || status === 503;
}

/** Key trong namespace `errors` của messages. Không bao giờ hiện mã lỗi thô cho người học. */
export function errorMessageKey(error: unknown): "sessionExpired" | "network" | "generic" {
  if (error instanceof ApiError) {
    if (error.status === 401) return "sessionExpired";
    return isUnavailableStatus(error.status) ? "network" : "generic";
  }
  return error instanceof TypeError ? "network" : "generic";
}
