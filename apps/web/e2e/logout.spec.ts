import { expect, test } from "@playwright/test";

test("đăng xuất thu hồi phiên, Back không mở lại hồ sơ", async ({ page, context, request }) => {
  await page.goto("/login?next=%2Fprofile");
  await page.getByLabel("Email").fill("an@example.com");
  await page.getByLabel("Mật khẩu").fill("mat-khau-dung");
  await page.getByRole("button", { name: "Đăng nhập" }).click();
  const name = page.getByText("An", { exact: true });
  await expect(name).toBeVisible();
  // Tạo một mục lịch sử có dữ liệu cá nhân trước mục sẽ đăng xuất.
  await page.goto("/profile?from=history");
  await expect(name).toBeVisible();
  const refresh = (await context.cookies()).find((item) => item.name === "eu_refresh");
  expect(refresh).toBeDefined();
  const logout = page.getByRole("button", { name: "Đăng xuất", exact: true });
  await expect(logout).toBeVisible();
  await logout.click();
  await expect(page).toHaveURL(/\/login$/);
  expect((await context.cookies()).map((item) => item.name)).not.toContain("eu_access");
  expect((await context.cookies()).map((item) => item.name)).not.toContain("eu_refresh");

  await page.goBack();
  await expect(page).toHaveURL(/\/login(?:\?|$)/);
  await expect(name).not.toBeVisible();
  await expect(page.getByLabel("Email")).toBeVisible();

  // Dùng phiên HTTP riêng, thử lại cookie cũ qua BFF mà không đổi cookie của trang.
  const replay = await request.post("/bff/auth/refresh", {
    headers: { origin: new URL(page.url()).origin, cookie: `eu_refresh=${refresh?.value}` },
  });
  expect(replay.status()).toBe(401);
});
