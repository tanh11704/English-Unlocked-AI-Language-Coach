import { expect, test } from "@playwright/test";

for (const status of [401, 502]) {
  test(`Cá nhân cho đăng nhập lại khi /me trả 401 và refresh trả ${status}`, async ({ page, context }) => {
    await page.goto("/login");
    await context.addCookies([{ name: "eu_access", value: "expired", url: page.url(), httpOnly: true }]);
    let attempts = 0;
    await page.route("**/bff/auth/refresh", async (route) => {
      attempts++;
      await context.clearCookies({ name: "eu_access" });
      await route.fulfill({
        status,
        contentType: "application/problem+json",
        json: { status, errorCode: status === 401 ? "UNAUTHENTICATED" : "INTERNAL_ERROR" },
      });
    });
    await page.goto("/profile?from=learn");
    const main = page.getByRole("main");
    await expect(main.getByRole("alert")).toContainText("Phiên đăng nhập đã hết hạn");
    expect(attempts).toBe(1);
    const login = main.getByRole("link", { name: /Đăng nhập/i });
    await expect(login).toBeVisible();
    await expect(main.getByRole("button", { name: "Thử lại" })).toHaveCount(0);
    await login.click();
    await expect(page).toHaveURL(/\/login\?next=%2Fprofile%3Ffrom%3Dlearn$/);
    await page.getByLabel("Email").fill("an@example.com");
    await page.getByLabel("Mật khẩu").fill("mat-khau-dung");
    await page.getByRole("button", { name: "Đăng nhập" }).click();
    await expect(page).toHaveURL(/\/profile\?from=learn$/);
    await expect(main.getByText("An", { exact: true })).toBeVisible();
    expect(attempts).toBe(1);
  });
}

test("English distinguishes an unavailable profile from an expired session", async ({ page, context }) => {
  await page.goto("/login");
  await context.addCookies([
    { name: "NEXT_LOCALE", value: "en", url: page.url() },
    { name: "eu_access", value: "expired", url: page.url(), httpOnly: true },
  ]);
  let unavailable = true;
  await page.route("**/bff/api/v1/me", async (route) => {
    if (!unavailable) return route.continue();
    await route.fulfill({ status: 502, json: { status: 502, errorCode: "INTERNAL_ERROR" } });
  });
  await page.goto("/profile");
  const main = page.getByRole("main");
  const retry = main.getByRole("button", { name: "Try again" });
  await expect(retry).toBeVisible();
  await expect(main.getByRole("link", { name: "Log in again" })).toHaveCount(0);

  unavailable = false;
  await retry.press("Enter");
  const login = main.getByRole("link", { name: "Log in again" });
  await expect(login).toBeVisible();
  await expect(retry).toHaveCount(0);
  await login.press("Enter");
  await expect(page).toHaveURL(/\/login\?next=%2Fprofile$/);
});
