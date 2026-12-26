import { expect, test } from "@playwright/test";

test("hết access cookie vẫn mở đúng trang Cá nhân và giữ query", async ({ page, context }) => {
  await page.goto("/login?next=%2Flearn");
  await page.getByLabel("Email").fill("an@example.com");
  await page.getByLabel("Mật khẩu").fill("mat-khau-dung");
  await page.getByRole("button", { name: "Đăng nhập" }).click();
  await expect(page).toHaveURL(/\/learn$/);

  const before = await context.cookies();
  const refresh = before.find((cookie) => cookie.name === "eu_refresh");
  expect(refresh?.path).toBe("/bff/auth");
  await context.clearCookies({ name: "eu_access" });
  await page.goto("/profile?from=learn");
  await expect(page).toHaveURL(/\/profile\?from=learn$/);
  await expect(page.getByText("An", { exact: true })).toBeVisible();

  const after = await context.cookies();
  for (const name of ["eu_access", "eu_refresh"]) {
    const cookie = after.find((item) => item.name === name);
    expect(cookie?.httpOnly).toBe(true);
    expect(cookie?.value).not.toBe(before.find((item) => item.name === name)?.value);
  }
});
