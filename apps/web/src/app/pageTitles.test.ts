// @vitest-environment node
import { readdirSync } from "node:fs";
import { join } from "node:path";
import { fileURLToPath } from "node:url";
import { describe, expect, it, vi } from "vitest";
import en from "../../messages/en.json";
import vi_ from "../../messages/vi.json";

type Messages = Record<string, Record<string, string>>;
const current = { messages: vi_ as Messages };

vi.mock("next-intl/server", () => ({
  getTranslations: async (ns: string) => (key: string) => current.messages[ns][key],
  getLocale: async () => "vi",
}));
vi.mock("next/headers", () => ({ cookies: async () => ({ get: () => undefined }) }));
vi.mock("@/theme/getTheme", () => ({ getTheme: async () => "light" }));

const appDir = fileURLToPath(new URL(".", import.meta.url));

/** page.tsx → [namespace, key] của tên trang. */
const PAGE_TITLES: Record<string, [string, string]> = {
  "(shell)/page.tsx": ["nav", "home"],
  "(shell)/learn/page.tsx": ["nav", "learn"],
  "(shell)/ai/page.tsx": ["nav", "ai"],
  "(shell)/progress/page.tsx": ["nav", "progress"],
  "(shell)/profile/page.tsx": ["nav", "profile"],
  "(shell)/mic-check/page.tsx": ["micCheck", "title"],
  "login/page.tsx": ["login", "title"],
};

type PageModule = { generateMetadata?: () => Promise<{ title?: unknown }> };

async function titleOf(page: string, messages: Messages) {
  current.messages = messages;
  const mod = (await import(join(appDir, page))) as PageModule;
  expect(mod.generateMetadata, `${page} thiếu generateMetadata`).toBeTypeOf("function");
  return (await mod.generateMetadata!()).title;
}

describe("tiêu đề tab trình duyệt của từng trang (M7)", () => {
  it("bảng PAGE_TITLES phủ đủ mọi page.tsx", () => {
    const pages = readdirSync(appDir, { recursive: true, encoding: "utf8" })
      .filter((f) => f.endsWith("page.tsx"))
      .sort();
    expect(pages.length).toBeGreaterThan(0);
    expect(pages).toEqual(Object.keys(PAGE_TITLES).sort());
  });

  describe.each([
    ["vi", vi_ as Messages],
    ["en", en as Messages],
  ])("%s", (_locale, messages) => {
    it.each(Object.entries(PAGE_TITLES))("%s: title là '<tên trang> · <tên app>'", async (page, [ns, key]) => {
      expect(messages[ns][key]).toBeTruthy();
      expect(await titleOf(page, messages)).toBe(`${messages[ns][key]} · ${messages.app.name}`);
    });

    it("không hai trang nào trùng title", async () => {
      const titles = [];
      for (const page of Object.keys(PAGE_TITLES)) titles.push(await titleOf(page, messages));
      expect(new Set(titles).size).toBe(titles.length);
    });
  });
});
