import type { MetadataRoute } from "next";
import tokens from "../../../../packages/design-tokens/tokens.json";
import vi from "../../messages/vi.json";

// Manifest chỉ có một ngôn ngữ (không đổi theo cookie NEXT_LOCALE), nên lấy chuỗi từ locale mặc định vi.
// Icon sinh bằng scripts/generate-icons.mjs từ cùng tokens.json.
export default function manifest(): MetadataRoute.Manifest {
  return {
    name: vi.app.name,
    short_name: vi.app.name,
    description: vi.app.description,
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
