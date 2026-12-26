/**
 * Chỉ cho quay về đường dẫn cùng origin, chống open redirect.
 * Phân tích bằng URL như trình duyệt (bỏ tab/LF/CR, hiểu "/\\" là "//") rồi so origin.
 */
export function safeNext(next: string | null): string {
  if (!next?.startsWith("/")) return "/";
  try {
    const url = new URL(next, window.location.origin);
    if (url.origin !== window.location.origin || url.pathname.startsWith("//")) return "/";
    return `${url.pathname}${url.search}${url.hash}`;
  } catch {
    return "/";
  }
}
