// Sinh tokens.css từ tokens.json. Không dùng dependency ngoài.
// Chạy: node packages/design-tokens/build-css.mjs
import { readFileSync, writeFileSync } from "node:fs";
import { fileURLToPath, pathToFileURL } from "node:url";

const HEADER = "/* Sinh từ tokens.json bằng `node packages/design-tokens/build-css.mjs`. Không sửa tay. */";

function block(selector, colorScheme, theme) {
  const lines = Object.entries(theme).map(([name, value]) => `  --${name}: ${value};`);
  return [`${selector} {`, `  color-scheme: ${colorScheme};`, ...lines, "}"].join("\n");
}

export function generateCss(tokens) {
  return [HEADER, block(":root", "light", tokens.light), block(".dark", "dark", tokens.dark)].join("\n\n") + "\n";
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const tokens = JSON.parse(readFileSync(new URL("./tokens.json", import.meta.url), "utf8"));
  const out = fileURLToPath(new URL("./tokens.css", import.meta.url));
  writeFileSync(out, generateCss(tokens));
  console.log(`Đã sinh ${out}`);
}
