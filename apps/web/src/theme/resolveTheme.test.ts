import { describe, expect, it } from "vitest";
import { resolveTheme } from "./theme";

describe("resolveTheme", () => {
  it("chưa có cookie thì dùng theme sáng", () => {
    expect(resolveTheme(undefined)).toBe("light");
  });

  it("dùng theme người học đã chọn", () => {
    expect(resolveTheme("dark")).toBe("dark");
    expect(resolveTheme("light")).toBe("light");
  });

  it("giá trị lạ thì về theme sáng", () => {
    expect(resolveTheme("system")).toBe("light");
  });
});
