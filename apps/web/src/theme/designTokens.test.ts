// @vitest-environment node
import { readFileSync } from "node:fs";
import { fileURLToPath } from "node:url";
import { describe, expect, it } from "vitest";
import { generateCss } from "../../../../packages/design-tokens/build-css.mjs";
import tokens from "../../../../packages/design-tokens/tokens.json";

const cssPath = fileURLToPath(new URL("../../../../packages/design-tokens/tokens.css", import.meta.url));
const themes = ["light", "dark"] as const;
const requiredTokens = [
  "background",
  "surface",
  "foreground",
  "muted-foreground",
  "primary",
  "primary-foreground",
  "border",
  "input-border",
  "ring",
];
// [chữ, nền]: chữ thường cần ≥ 4.5:1 (WCAG 1.4.3).
const textPairs = [
  ["foreground", "background"],
  ["foreground", "surface"],
  ["muted-foreground", "background"],
  ["muted-foreground", "surface"],
  ["primary-foreground", "primary"],
  ["primary", "background"],
] as const;

function luminance(hex: string) {
  const [r, g, b] = [1, 3, 5].map((i) => {
    const c = parseInt(hex.slice(i, i + 2), 16) / 255;
    return c <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4;
  });
  return 0.2126 * r + 0.7152 * g + 0.0722 * b;
}

function contrast(a: string, b: string) {
  const [hi, lo] = [luminance(a), luminance(b)].sort((x, y) => y - x);
  return (hi + 0.05) / (lo + 0.05);
}

const palette = tokens as Record<(typeof themes)[number], Record<string, string>>;

describe("design tokens", () => {
  it.each(themes)("theme %s có đủ token, dạng #rrggbb", (theme) => {
    expect(Object.keys(palette[theme])).toEqual(expect.arrayContaining(requiredTokens));
    for (const value of Object.values(palette[theme])) expect(value).toMatch(/^#[0-9a-f]{6}$/i);
  });

  it("hai theme có cùng tập token", () => {
    expect(Object.keys(palette.light).length).toBeGreaterThan(0);
    expect(Object.keys(palette.dark).sort()).toEqual(Object.keys(palette.light).sort());
  });

  it.each(themes.flatMap((theme) => textPairs.map(([fg, bg]) => [theme, fg, bg] as const)))(
    "%s: %s trên %s đạt contrast ≥ 4.5:1",
    (theme, fg, bg) => {
      expect(palette[theme][fg], fg).toBeDefined();
      expect(palette[theme][bg], bg).toBeDefined();
      expect(contrast(palette[theme][fg], palette[theme][bg])).toBeGreaterThanOrEqual(4.5);
    },
  );

  // Ranh giới ô nhập là thành phần giao diện cần nhận ra được (WCAG 1.4.11). Viền thẻ chỉ trang trí nên không xét.
  it.each(themes.flatMap((theme) => (["surface", "background"] as const).map((bg) => [theme, bg] as const)))(
    "%s: viền ô nhập (input-border) trên %s đạt ≥ 3:1 (WCAG 1.4.11)",
    (theme, bg) => {
      expect(palette[theme]["input-border"], "input-border").toBeDefined();
      expect(contrast(palette[theme]["input-border"], palette[theme][bg])).toBeGreaterThanOrEqual(3);
    },
  );

  it.each(themes)("%s: vòng focus nổi trên nền ≥ 3:1 (WCAG 1.4.11)", (theme) => {
    expect(palette[theme].ring).toBeDefined();
    expect(contrast(palette[theme].ring, palette[theme].background)).toBeGreaterThanOrEqual(3);
  });

  it("tokens.css khớp đúng kết quả sinh từ tokens.json (không sửa tay)", () => {
    expect(readFileSync(cssPath, "utf8")).toBe(generateCss(palette));
  });
});
