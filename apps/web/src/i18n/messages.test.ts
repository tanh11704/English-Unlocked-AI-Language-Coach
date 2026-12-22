import { describe, expect, it } from "vitest";
import en from "../../messages/en.json";
import vi from "../../messages/vi.json";

type Tree = { [key: string]: string | Tree };

function flatten(tree: Tree, prefix = ""): Record<string, string> {
  return Object.entries(tree).reduce<Record<string, string>>((acc, [key, value]) => {
    const path = prefix ? `${prefix}.${key}` : key;
    return typeof value === "string" ? { ...acc, [path]: value } : { ...acc, ...flatten(value, path) };
  }, {});
}

const requiredKeys = [
  "app.name",
  "nav.label",
  "nav.home",
  "nav.learn",
  "nav.ai",
  "nav.progress",
  "nav.profile",
  "locale.label",
  "locale.vi",
  "locale.en",
];

describe("messages VI/EN", () => {
  const flatVi = flatten(vi as Tree);
  const flatEn = flatten(en as Tree);

  it("vi có đủ key bắt buộc của shell", () => {
    expect(Object.keys(flatVi)).toEqual(expect.arrayContaining(requiredKeys));
  });

  it("en có đúng tập key của vi", () => {
    expect(Object.keys(flatEn).sort()).toEqual(Object.keys(flatVi).sort());
    expect(Object.keys(flatVi).length).toBeGreaterThan(0);
  });

  it("không có chuỗi rỗng", () => {
    expect(Object.keys(flatVi).length).toBeGreaterThan(0);
    expect(Object.keys(flatEn).length).toBeGreaterThan(0);
    const empty = [...Object.entries(flatVi), ...Object.entries(flatEn)].filter(([, v]) => v.trim() === "");
    expect(empty).toEqual([]);
  });

  it("ngôn ngữ giao diện được gọi đúng tên, tách khỏi ngôn ngữ đang học", () => {
    expect(flatVi["locale.label"]).toBe("Ngôn ngữ giao diện");
    expect(flatEn["locale.label"]).toBe("Interface language");
  });
});
