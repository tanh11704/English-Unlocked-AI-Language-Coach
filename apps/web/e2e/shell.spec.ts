import { expect, test } from "@playwright/test";

const USER = { email: "an@example.com", password: "mat-khau-dung" };
const TABS = ["Trang chủ", "Học", "Luyện AI", "Tiến độ", "Cá nhân"];

test("mở app, đăng nhập, vào shell tiếng Việt với phiên trong cookie httpOnly", async ({ page, context }) => {
  await page.goto("/learn");
  await expect(page).toHaveURL(/\/login\?next=%2Flearn$/);
  await expect(page.locator("html")).toHaveAttribute("lang", "vi");

  await page.getByLabel("Email").fill(USER.email);
  await page.getByLabel("Mật khẩu").fill(USER.password);
  await page.getByRole("button", { name: "Đăng nhập" }).click();

  await expect(page).toHaveURL(/\/learn$/);
  const nav = page.getByRole("navigation", { name: "Điều hướng chính" });
  await expect(nav.getByRole("link")).toHaveText(TABS);
  await expect(nav.getByRole("link", { name: "Học" })).toHaveAttribute("aria-current", "page");

  const session = (await context.cookies()).find((c) => c.name === "eu_access");
  expect(session?.httpOnly).toBe(true);
  expect(await page.evaluate(() => document.cookie)).not.toContain("eu_access");

  // Trình duyệt gọi /me qua BFF; BFF gắn Bearer từ cookie.
  const me = await page.evaluate(async () => (await fetch("/bff/api/v1/me")).json());
  expect(me).toMatchObject({ email: USER.email, displayName: "An" });
});

test("Cá nhân: chọn English đổi giao diện và html lang, tải lại vẫn giữ; chọn lại Tiếng Việt thì về VI", async ({ page }) => {
  await page.goto("/login?next=%2Fprofile");
  await page.getByLabel("Email").fill(USER.email);
  await page.getByLabel("Mật khẩu").fill(USER.password);
  await page.getByRole("button", { name: "Đăng nhập" }).click();
  await expect(page).toHaveURL(/\/profile$/);

  await page.getByRole("radiogroup", { name: "Ngôn ngữ giao diện" }).getByRole("radio", { name: "English" }).check();
  await expect(page.locator("html")).toHaveAttribute("lang", "en");
  await expect(page.getByRole("heading", { level: 1 })).toHaveText("Profile");
  await expect(page.getByRole("navigation", { name: "Main navigation" })).toBeVisible();
  await expect(page).toHaveTitle("Profile · English Unlocked");

  await page.reload();
  await expect(page.locator("html")).toHaveAttribute("lang", "en");
  await expect(page.getByRole("heading", { level: 1 })).toHaveText("Profile");

  await page.getByRole("radiogroup", { name: "Interface language" }).getByRole("radio", { name: "Tiếng Việt" }).check();
  await expect(page.locator("html")).toHaveAttribute("lang", "vi");
  await expect(page.getByRole("heading", { level: 1 })).toHaveText("Cá nhân");
});

test("sai mật khẩu: báo nhẹ nhàng, vẫn ở trang đăng nhập", async ({ page }) => {
  await page.goto("/login");
  await page.getByLabel("Email").fill(USER.email);
  await page.getByLabel("Mật khẩu").fill("sai-mat-khau");
  await page.getByRole("button", { name: "Đăng nhập" }).click();

  await expect(page.locator("form").getByRole("alert")).toHaveText("Email hoặc mật khẩu chưa đúng. Bạn kiểm tra lại nhé.");
  await expect(page).toHaveURL(/\/login$/);
});

test("PWA: trang có manifest và service worker /sw.js được kích hoạt", async ({ page }) => {
  await page.goto("/login");
  await expect(page.locator('link[rel="manifest"]')).toHaveAttribute("href", "/manifest.webmanifest");
  const sw = await page.evaluate(async () => (await navigator.serviceWorker.ready).active?.scriptURL);
  expect(sw).toMatch(/\/sw\.js$/);
});
