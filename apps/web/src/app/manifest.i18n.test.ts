// @vitest-environment node
import { describe, expect, it, vi } from "vitest";

// Giá trị lính canh: nếu manifest còn chuỗi cứng thì sẽ không khớp.
vi.mock("../../messages/vi.json", () => ({
  default: { app: { name: "SENTINEL_NAME", description: "SENTINEL_DESCRIPTION" } },
}));

describe("manifest lấy chuỗi từ messages/vi.json (L3)", () => {
  it("name, short_name, description không hardcode", async () => {
    const { default: manifest } = await import("./manifest");
    expect(manifest()).toMatchObject({
      name: "SENTINEL_NAME",
      short_name: "SENTINEL_NAME",
      description: "SENTINEL_DESCRIPTION",
      lang: "vi",
    });
  });
});
