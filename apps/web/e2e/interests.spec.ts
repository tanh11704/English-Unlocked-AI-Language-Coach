import { expect, test } from "@playwright/test";

for (const width of [375, 1280]) {
  test(`chủ đề đã lưu hiện trong gợi ý Flex Talk ở ${width}px`, async ({ page }) => {
    await page.setViewportSize({ width, height: 820 });
    let stored: unknown;
    let fail = true;
    await page.route("**/bff/api/v1/me/interests", async route => {
      if (route.request().method() === "PUT") {
        if (fail) {
          fail = false;
          return route.fulfill({ status: 502 });
        }
        stored = route.request().postDataJSON();
      }
      return route.fulfill(stored ? { json: stored } : { status: 204 });
    });
    await page.goto("/login?next=%2Fprofile");
    await page.getByLabel("Email").fill("an@example.com");
    await page.getByLabel("Mật khẩu").fill("mat-khau-dung");
    await page.getByRole("button", { name: "Đăng nhập" }).click();
    const open = page.getByRole("button", { name: "Chủ đề quan tâm" });
    await open.click();
    const save = page.getByRole("button", { name: "Lưu chủ đề" });
    const custom = page.getByLabel("Chủ đề riêng", { exact: true });
    const choices = ["Đồ ăn", "Du lịch", "Âm nhạc"];
    if (width === 375) {
      await custom.fill(" Nuôi mèo ");
    } else {
      await page.getByLabel(choices[0]).check();
      await page.getByLabel(choices[1]).check();
      await save.click();
      await expect(page.getByRole("main").getByRole("alert")).toContainText("ít nhất 3");
      await page.getByLabel(choices[2]).check();
    }
    await save.click();
    await expect(page.getByRole("main").getByRole("alert")).toContainText("Chưa lưu được");
    await save.click();
    await expect(page.getByText(/Đã lưu chủ đề/)).toBeVisible();
    await page.reload();
    await open.click();
    if (width === 375) await expect(custom).toHaveValue("Nuôi mèo");
    else for (const label of choices) await expect(page.getByLabel(label)).toBeChecked();
    await page.getByRole("link", { name: "Luyện AI" }).click();
    await expect(page.getByRole("heading", { name: "Gợi ý Flex Talk" })).toBeVisible();
    await expect(page.getByRole("listitem").filter({ hasText: /Nuôi mèo|Đồ ăn|Du lịch|Âm nhạc/ }))
      .toHaveText(width === 375 ? ["Nuôi mèo"] : ["Du lịch", "Đồ ăn", "Âm nhạc"]);
  });
}
