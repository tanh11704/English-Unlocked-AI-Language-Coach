import { describe, expect, it } from "vitest";
import { resolveLocale } from "./resolveLocale";

describe("resolveLocale", () => {
  it("mặc định là vi khi chưa có cookie, không theo ngôn ngữ trình duyệt", () => {
    expect(resolveLocale(undefined)).toBe("vi");
  });

  it("dùng en khi người học đã chọn en", () => {
    expect(resolveLocale("en")).toBe("en");
  });

  it("về vi khi cookie có giá trị không hỗ trợ", () => {
    expect(resolveLocale("fr")).toBe("vi");
    expect(resolveLocale("")).toBe("vi");
  });
});
