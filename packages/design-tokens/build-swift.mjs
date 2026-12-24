// Sinh Tokens.swift cho iOS từ tokens.json. Không dùng dependency ngoài.
// Chạy: node packages/design-tokens/build-swift.mjs
import { readFileSync, writeFileSync } from "node:fs";
import { fileURLToPath, pathToFileURL } from "node:url";

const HEADER = "// Sinh từ packages/design-tokens/tokens.json bằng `node packages/design-tokens/build-swift.mjs`. Không sửa tay.";

const camel = (name) => name.replace(/-([a-z])/g, (_, c) => c.toUpperCase());
const hex = (value) => `0x${value.slice(1).toLowerCase()}`;

function colors(tokens) {
  return Object.keys(tokens.light).map(
    (name) => `    static let ${camel(name)} = SwiftUI.Color(light: ${hex(tokens.light[name])}, dark: ${hex(tokens.dark[name])})`,
  );
}

function spacing(tokens) {
  return Object.entries(tokens.spacing ?? {}).map(([name, value]) => `    static let ${camel(name)}: CGFloat = ${value}`);
}

// Dùng text style để giữ Dynamic Type: chữ phóng theo cài đặt cỡ chữ của máy.
function typography(tokens) {
  return Object.entries(tokens.typography ?? {}).map(
    ([name, { style, weight }]) => `    static let ${camel(name)} = SwiftUI.Font.system(.${style}, weight: .${weight})`,
  );
}

// Thụt lề 2 dấu cách theo mặc định của swift-format để hook định dạng không làm lệch file sinh ra.
// Init Color(light:dark:) nằm ở Core/DesignSystem/Color+Hex.swift.
export function generateSwift(tokens) {
  return [
    HEADER,
    "import SwiftUI",
    "",
    "enum DesignTokens {",
    "  enum Color {",
    ...colors(tokens),
    "  }",
    "",
    "  enum Spacing {",
    ...spacing(tokens),
    "  }",
    "",
    "  enum Typography {",
    ...typography(tokens),
    "  }",
    "}",
    "",
  ].join("\n");
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const tokens = JSON.parse(readFileSync(new URL("./tokens.json", import.meta.url), "utf8"));
  const out = fileURLToPath(new URL("../../apps/ios/EnglishUnlocked/Core/DesignSystem/Tokens.swift", import.meta.url));
  writeFileSync(out, generateSwift(tokens));
  console.log(`Đã sinh ${out}`);
}
