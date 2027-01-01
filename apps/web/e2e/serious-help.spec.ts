import { expect, test } from "@playwright/test";

for (const width of [375, 1280]) {
  test(`Luyện AI: chưa hiện nút tắt đùa, một lần chạm là chọn được chủ đề ở ${width}px`, async ({ page }, testInfo) => {
    await page.setViewportSize({ width, height: 820 });
    let available = false;
    await page.route("**/bff/api/v1/me/interests", (route) => {
      if (available) return route.fulfill({ status: 204 });
      return route.fulfill({ status: 502 });
    });
    await page.goto("/login?next=%2Fai");
    await page.getByLabel("Email").fill("an@example.com");
    await page.getByLabel("Mật khẩu").fill("mat-khau-dung");
    await page.getByRole("button", { name: "Đăng nhập" }).click();
    const main = page.getByRole("main");
    await expect(main.getByRole("alert")).toHaveText("Chưa tải được chủ đề.");
    available = true;
    await main.getByRole("button", { name: "Thử lại" }).click();
    await expect(main.getByRole("alert")).toHaveCount(0);
    await expect.soft(page.getByRole("button", { name: "Nghiêm túc giúp tôi" })).toHaveCount(0);
    await page.screenshot({ path: testInfo.outputPath(`ai-${width}.png`) });
    await main.getByRole("link", { name: "Chọn chủ đề" }).click({ timeout: 5000 });
    await expect(page.getByLabel("Chủ đề riêng", { exact: true })).toBeVisible();
  });
}
