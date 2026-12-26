import { expect, type Page, test } from "@playwright/test";

async function openProfile(page: Page) {
  await page.goto("/login?next=%2Fprofile");
  await page.getByLabel("Email").fill("an@example.com");
  await page.getByLabel("Mật khẩu").fill("mat-khau-dung");
  await page.getByRole("button", { name: "Đăng nhập" }).click();
  await expect(page.getByText("An", { exact: true })).toBeVisible();
}

test("gateway trả 502 trước BFF thì báo chưa đăng xuất và cho thử lại", async ({ page, context }) => {
  await openProfile(page);
  await page.route("**/bff/auth/logout", (route) => route.fulfill({
    status: 502,
    contentType: "text/html",
    body: "Bad Gateway",
  }), { times: 1 });

  const logout = page.getByRole("button", { name: "Đăng xuất", exact: true });
  await logout.click();
  await expect(page.getByRole("main").getByRole("alert")).toHaveText("Chưa đăng xuất được. Bạn thử lại nhé.");
  await expect(page).toHaveURL(/\/profile$/);
  expect((await context.cookies()).map((cookie) => cookie.name)).toEqual(
    expect.arrayContaining(["eu_access", "eu_refresh"]),
  );

  await logout.click();
  await expect(page).toHaveURL(/\/login$/);
  expect((await context.cookies()).filter((cookie) => ["eu_access", "eu_refresh"].includes(cookie.name))).toHaveLength(0);
});

test("đăng xuất ở tab A rồi Back ở tab B không hiện tên người học cũ", async ({ page, context }) => {
  await openProfile(page);
  const other = await context.newPage();
  await other.goto("/profile");
  const name = other.getByText("An", { exact: true });
  await expect(name).toBeVisible();
  await other.getByRole("link", { name: "Học", exact: true }).click();
  await expect(other).toHaveURL(/\/learn$/);

  await page.bringToFront();
  await page.getByRole("button", { name: "Đăng xuất", exact: true }).click();
  await expect(page).toHaveURL(/\/login$/);
  expect((await context.cookies()).filter((cookie) => ["eu_access", "eu_refresh"].includes(cookie.name))).toHaveLength(0);

  await other.bringToFront();
  await other.goBack();
  await expect(other).toHaveURL(/\/login(?:\?|$)/);
  await expect(name).not.toBeVisible();
  await expect(other.getByLabel("Email")).toBeVisible();
});

test("BFF đã xóa cookie nhưng backend lỗi thì báo chỉ đăng xuất cục bộ", async ({ page, context }) => {
  await openProfile(page);
  const refresh = (await context.cookies()).find((item) => item.name === "eu_refresh");
  if (!refresh) throw new Error("Thiếu refresh cookie");
  await context.addCookies([{ ...refresh, value: "logout-unavailable" }]);
  await page.getByRole("button", { name: "Đăng xuất", exact: true }).click();
  await expect(page).toHaveURL(/\/login\?logout=local$/);
  await expect(page.getByRole("main").getByRole("status")).toContainText("Đã xóa phiên trên trình duyệt này");
  expect((await context.cookies()).filter((cookie) => ["eu_access", "eu_refresh"].includes(cookie.name))).toHaveLength(0);
});
