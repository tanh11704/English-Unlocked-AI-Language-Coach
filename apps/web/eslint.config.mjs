import { FlatCompat } from "@eslint/eslintrc";
import { dirname } from "node:path";
import { fileURLToPath } from "node:url";

const compat = new FlatCompat({
  baseDirectory: dirname(fileURLToPath(import.meta.url)),
});

// Thuộc tính người học đọc hoặc screen reader đọc to, phải đi qua i18n.
const TEXT_ATTRIBUTES = "/^(aria-label|placeholder|alt|title)$/";

const config = [
  { ignores: ["next-env.d.ts", ".next/**", "node_modules/**", "src/api/generated/**", "public/sw.js"] },
  ...compat.extends("next/core-web-vitals", "next/typescript"),
  {
    files: ["src/**/*.tsx"],
    ignores: ["src/**/*.test.tsx"],
    rules: {
      "react/jsx-no-literals": ["error", { noStrings: true, ignoreProps: true }],
      "no-restricted-syntax": [
        "error",
        // Bắt mọi chuỗi trong giá trị thuộc tính (kể cả trong ?:, &&, ||, +), trừ đối số của t().
        ...[
          `JSXAttribute[name.name=${TEXT_ATTRIBUTES}] Literal[raw=/^['"]/]:not(CallExpression > Literal)`,
          `JSXAttribute[name.name=${TEXT_ATTRIBUTES}] TemplateLiteral:not(CallExpression > TemplateLiteral)`,
        ].map((selector) => ({
          selector,
          message: "Không hardcode chuỗi hiển thị trong aria-label, placeholder, alt, title. Lấy qua next-intl t().",
        })),
      ],
    },
  },
];

export default config;
