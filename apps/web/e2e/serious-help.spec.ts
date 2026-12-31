import { expect, test } from "@playwright/test";

for (const width of [375, 1280]) {
  test(`tắt đùa một lần, giữ khi tải lại gợi ý ở ${width}px`, async ({ page }) => {
    await page.setViewportSize({ width, height: 820 });
    let available = false;
    await page.route("**/bff/api/v1/me/interests", (route) => {
      if (available) return route.fulfill({ json: { tags: ["music"] } });
      return route.fulfill({ status: 502 });
    });
    await page.goto("/login?next=%2Fai");
    await page.getByLabel("Email").fill("an@example.com");
    await page.getByLabel("Mật khẩu").fill("mat-khau-dung");
    await page.getByRole("button", { name: "Đăng nhập" }).click();
    const button = page.getByRole("button", { name: "Nghiêm túc giúp tôi" });
    const status = page.getByText("Đã tắt đùa trong phiên này.");
    if (width === 375) await button.tap();
    else await button.press("Enter");
    await expect(status).toBeVisible();
    await expect(page.getByRole("main").getByRole("alert")).toHaveText("Chưa tải được chủ đề.");
    available = true;
    await page.getByRole("button", { name: "Thử lại" }).click();
    await expect(page.getByText("Âm nhạc")).toBeVisible();
    await expect(status).toBeVisible();
    await expect(button).toHaveCount(0);
  });
}
