// @vitest-environment node
import { describe, expect, it, vi } from "vitest";
import en from "../../messages/en.json";
import vi_ from "../../messages/vi.json";

const current = { messages: vi_ as Record<string, Record<string, string>> };

vi.mock("next-intl/server", () => ({
  getTranslations: async (ns: string) => (key: string) => current.messages[ns][key],
  getLocale: async () => "vi",
}));

describe("metadata của layout", () => {
  it("title và description lấy từ messages theo locale", async () => {
    const { generateMetadata } = await import("./layout");

    current.messages = vi_;
    expect(await generateMetadata()).toEqual({ title: vi_.app.name, description: vi_.app.description });

    current.messages = en;
    expect(await generateMetadata()).toEqual({ title: en.app.name, description: en.app.description });
  });

  it("page.tsx không khai báo metadata tĩnh riêng", async () => {
    const page = await import("./page");
    expect(page).not.toHaveProperty("metadata");
  });
});
