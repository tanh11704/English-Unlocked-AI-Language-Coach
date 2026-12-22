// @vitest-environment node
import { readFileSync } from "node:fs";
import { fileURLToPath } from "node:url";
import { describe, expect, it } from "vitest";
import tokens from "../../../../packages/design-tokens/tokens.json";
import manifest from "./manifest";

const publicDir = fileURLToPath(new URL("../../public", import.meta.url));

function pngSize(path: string) {
  const buf = readFileSync(`${publicDir}${path}`);
  expect(buf.subarray(1, 4).toString("ascii"), path).toBe("PNG");
  return { width: buf.readUInt32BE(16), height: buf.readUInt32BE(20) };
}

describe("web app manifest", () => {
  const m = manifest();

  it("đủ trường để Android cho cài: tên, start_url, standalone, màu", () => {
    expect(m).toMatchObject({
      name: "English Unlocked",
      short_name: "English Unlocked",
      start_url: "/",
      scope: "/",
      display: "standalone",
      lang: "vi",
      background_color: tokens.light.background,
      theme_color: tokens.light.primary,
    });
  });

  it("có icon 192 và 512, có bản maskable, file PNG đúng kích thước", () => {
    const icons = m.icons ?? [];
    for (const size of [192, 512]) {
      const icon = icons.find((i) => i.sizes === `${size}x${size}` && (i.purpose ?? "any") === "any");
      expect(icon, `icon ${size}`).toBeDefined();
      expect(pngSize(icon!.src)).toEqual({ width: size, height: size });
    }
    const maskable = icons.find((i) => i.purpose === "maskable");
    expect(maskable, "icon maskable").toBeDefined();
    expect(pngSize(maskable!.src)).toEqual({ width: 512, height: 512 });
  });
});
