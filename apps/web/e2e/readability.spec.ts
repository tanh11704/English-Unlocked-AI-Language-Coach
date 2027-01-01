import { expect, test } from "@playwright/test";

for (const theme of ["light", "dark"] as const) {
  test(`viền ô nhập trong Cá nhân đạt tương phản 3:1 (${theme})`, async ({ page }, testInfo) => {
    await page.setViewportSize({ width: 375, height: 820 });
    await page.route("**/bff/api/v1/me/learner-profile", (route) => route.fulfill({ status: 204 }));
    await page.route("**/bff/api/v1/me/interests", (route) => route.fulfill({ status: 204 }));
    await page.goto("/login?next=%2Fprofile");
    await page.getByLabel("Email").fill("an@example.com");
    await page.getByLabel("Mật khẩu").fill("mat-khau-dung");
    await page.getByRole("button", { name: "Đăng nhập", exact: true }).click();
    if (theme === "dark") await page.getByText("Chế độ tối").click();
    await expect(page.locator("html")).toHaveClass(theme === "dark" ? /\bdark\b/ : /^(?!.*\bdark\b)/);
    await page.getByRole("button", { name: "Hồ sơ học tập" }).click();
    await page.getByRole("button", { name: "Chủ đề quan tâm" }).click();
    await expect(page.getByLabel("Mức đùa khi sửa lỗi")).toBeVisible();
    await expect(page.getByLabel("Chủ đề riêng", { exact: true })).toBeVisible();
    await page.screenshot({ path: testInfo.outputPath(`profile-${theme}.png`), fullPage: true });
    const ratios = await page.getByRole("main").locator("form :is(select, input:not([type=checkbox]))").evaluateAll((fields) => {
      const canvas = document.createElement("canvas").getContext("2d", { willReadFrequently: true })!;
      function luminance(color: string) {
        canvas.fillStyle = color;
        canvas.fillRect(0, 0, 1, 1);
        const [r, g, b] = [...canvas.getImageData(0, 0, 1, 1).data].map((v) => {
          const c = v / 255;
          return c <= 0.04045 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4;
        });
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
      }
      return fields.map((field) => {
        const style = getComputedStyle(field);
        const [low, high] = [luminance(style.borderTopColor), luminance(style.backgroundColor)].sort((a, b) => a - b);
        return { name: (field as HTMLInputElement).name || field.id || field.tagName, ratio: (high + 0.05) / (low + 0.05) };
      });
    });
    expect(ratios.length).toBeGreaterThanOrEqual(7);
    for (const { name, ratio } of ratios) expect.soft(ratio, name).toBeGreaterThanOrEqual(3);
  });
}
