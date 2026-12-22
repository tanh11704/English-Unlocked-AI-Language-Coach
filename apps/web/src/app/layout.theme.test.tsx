// @vitest-environment node
import type { ReactNode } from "react";
import { renderToStaticMarkup } from "react-dom/server";
import { beforeEach, describe, expect, it, vi } from "vitest";

const cookieJar = new Map<string, string>();

vi.mock("next/headers", () => ({
  cookies: async () => ({ get: (name: string) => (cookieJar.has(name) ? { value: cookieJar.get(name) } : undefined) }),
}));
vi.mock("next-intl/server", () => ({ getLocale: async () => "vi", getTranslations: async () => (k: string) => k }));
vi.mock("next-intl", () => ({ NextIntlClientProvider: ({ children }: { children: ReactNode }) => children }));

async function renderHtmlTag() {
  const { default: RootLayout } = await import("./layout");
  const html = renderToStaticMarkup(await RootLayout({ children: null }));
  return html.match(/<html[^>]*>/)?.[0] ?? "";
}

describe("RootLayout render theme từ cookie phía server", () => {
  beforeEach(() => cookieJar.clear());

  it("chưa có cookie thì không có class dark", async () => {
    expect(await renderHtmlTag()).not.toMatch(/class="[^"]*\bdark\b/);
  });

  it("cookie eu_theme=dark thì <html> có class dark ngay từ HTML đầu tiên", async () => {
    cookieJar.set("eu_theme", "dark");
    expect(await renderHtmlTag()).toMatch(/class="[^"]*\bdark\b/);
  });
});
