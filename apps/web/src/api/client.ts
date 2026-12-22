import createClient from "openapi-fetch";
import type { paths } from "./schema";

/** URL tuyệt đối tới BFF cùng origin. Trình duyệt không gọi thẳng backend. */
export function bffUrl(path = ""): string {
  return `${globalThis.location?.origin ?? ""}/bff${path}`;
}

export const api = createClient<paths>({
  baseUrl: bffUrl(),
  // Lấy fetch lúc gọi, không phải lúc tạo client.
  fetch: (request) => globalThis.fetch(request),
});
