import { defineConfig, devices } from "@playwright/test";

const STUB_PORT = 18765;
const APP_PORT = 3100;

export default defineConfig({
  testDir: "./e2e",
  fullyParallel: false,
  forbidOnly: !!process.env.CI,
  retries: process.env.CI ? 1 : 0,
  reporter: [["list"]],
  use: {
    baseURL: `http://localhost:${APP_PORT}`,
    locale: "en-US", // Trình duyệt tiếng Anh: app vẫn phải mặc định tiếng Việt.
    trace: "retain-on-failure",
  },
  projects: [{ name: "android-chrome", use: { ...devices["Pixel 7"] } }],
  webServer: [
    {
      command: `node e2e/stub-backend.mjs`,
      url: `http://127.0.0.1:${STUB_PORT}/health`,
      env: { STUB_PORT: String(STUB_PORT) },
      reuseExistingServer: false,
    },
    {
      // Bản production: service worker chỉ đăng ký ở production.
      command: `pnpm run build && pnpm run start -p ${APP_PORT}`,
      url: `http://localhost:${APP_PORT}/login`,
      env: { API_URL: `http://127.0.0.1:${STUB_PORT}` },
      timeout: 240_000,
      reuseExistingServer: false,
    },
  ],
});
