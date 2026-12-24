// Chạy: node --test packages/design-tokens/
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { test } from "node:test";
import { generateSwift } from "./build-swift.mjs";

const tokens = JSON.parse(readFileSync(new URL("./tokens.json", import.meta.url), "utf8"));
const swiftPath = new URL("../../apps/ios/EnglishUnlocked/Core/DesignSystem/Tokens.swift", import.meta.url);

test("mỗi màu có cả giá trị sáng và tối dưới dạng camelCase", () => {
  const swift = generateSwift({
    light: { "muted-foreground": "#475569" },
    dark: { "muted-foreground": "#a3b1c6" },
    spacing: {},
    typography: {},
  });
  assert.match(swift, /static let mutedForeground = SwiftUI\.Color\(light: 0x475569, dark: 0xa3b1c6\)/);
});

test("spacing sinh hằng CGFloat theo point", () => {
  const swift = generateSwift({ light: {}, dark: {}, spacing: { md: 16 }, typography: {} });
  assert.match(swift, /static let md: CGFloat = 16/);
});

test("typography dùng text style của Dynamic Type để chữ phóng theo cài đặt máy", () => {
  const swift = generateSwift({
    light: {},
    dark: {},
    spacing: {},
    typography: { title: { style: "title2", weight: "bold" } },
  });
  assert.match(swift, /static let title = SwiftUI\.Font\.system\(\.title2, weight: \.bold\)/);
});

test("tokens.json có spacing và typography cho iOS", () => {
  assert.ok(Object.keys(tokens.spacing ?? {}).length > 0, "thiếu spacing");
  assert.ok(Object.keys(tokens.typography ?? {}).length > 0, "thiếu typography");
});

test("Tokens.swift khớp kết quả sinh từ tokens.json (không sửa tay)", () => {
  let committed = "";
  try {
    committed = readFileSync(swiftPath, "utf8");
  } catch {
    assert.fail("chưa có Tokens.swift");
  }
  assert.equal(committed, generateSwift(tokens));
});
