// @vitest-environment node
import { readdirSync } from "node:fs";
import { join } from "node:path";
import { fileURLToPath } from "node:url";
import { describe, expect, it, vi } from "vitest";
import en from "../../messages/en.json";
import vi_ from "../../messages/vi.json";

const current = { messages: vi_ as Record<string, Record<string, string>> };

vi.mock("next-intl/server", () => ({
  getTranslations: async (ns: string) => (key: string) => current.messages[ns][key],
  getLocale: async () => "vi",
}));
vi.mock("next/headers", () => ({ cookies: async () => ({ get: () => undefined }) }));
vi.mock("@/theme/getTheme", () => ({ getTheme: async () => "light" }));
vi.mock("next-intl", () => ({
  useTranslations: () => (key: string) => key,
}));

describe("metadata của layout", () => {
  it("title và description lấy từ messages theo locale", async () => {
    const { generateMetadata } = await import("./layout");

    current.messages = vi_;
    expect(await generateMetadata()).toEqual({ title: vi_.app.name, description: vi_.app.description });

    current.messages = en;
    expect(await generateMetadata()).toEqual({ title: en.app.name, description: en.app.description });
  });

  it("không page.tsx nào khai báo metadata tĩnh riêng", async () => {
    const appDir = fileURLToPath(new URL(".", import.meta.url));
    const pages = readdirSync(appDir, { recursive: true, encoding: "utf8" }).filter((f) => f.endsWith("page.tsx"));
    expect(pages.length).toBeGreaterThan(0);
    for (const page of pages) {
      expect(await import(join(appDir, page)), page).not.toHaveProperty("metadata");
    }
  });
});
