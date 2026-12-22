import { FlatCompat } from "@eslint/eslintrc";
import { dirname } from "node:path";
import { fileURLToPath } from "node:url";

const compat = new FlatCompat({
  baseDirectory: dirname(fileURLToPath(import.meta.url)),
});

const config = [
  { ignores: ["next-env.d.ts", ".next/**", "node_modules/**", "src/api/schema.d.ts", "public/sw.js"] },
  ...compat.extends("next/core-web-vitals", "next/typescript"),
];

export default config;
