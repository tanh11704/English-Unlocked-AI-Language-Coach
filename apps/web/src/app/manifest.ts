import type { MetadataRoute } from "next";
import tokens from "../../../../packages/design-tokens/tokens.json";

// Icon sinh bằng scripts/generate-icons.mjs từ cùng tokens.json.
export default function manifest(): MetadataRoute.Manifest {
  return {
    name: "English Unlocked",
    short_name: "English Unlocked",
    description: "Huấn luyện viên tiếng Anh cùng AI",
    start_url: "/",
    scope: "/",
    display: "standalone",
    lang: "vi",
    background_color: tokens.light.background,
    theme_color: tokens.light.primary,
    icons: [
      { src: "/icons/icon-192.png", sizes: "192x192", type: "image/png", purpose: "any" },
      { src: "/icons/icon-512.png", sizes: "512x512", type: "image/png", purpose: "any" },
      { src: "/icons/icon-maskable-512.png", sizes: "512x512", type: "image/png", purpose: "maskable" },
    ],
  };
}
