import { expect, test } from "@playwright/test";

test("xem trước ngay khi đổi phong cách và mức đùa trên điện thoại", async ({ page }) => {
  await page.setViewportSize({ width: 375, height: 820 });
  await page.route("**/bff/api/v1/me/learner-profile", (route) => route.fulfill({ status: 204 }));
  await page.goto("/login?next=%2Fprofile");
  await page.getByLabel("Email").fill("an@example.com");
  await page.getByLabel("Mật khẩu").fill("mat-khau-dung");
  await page.getByRole("button", { name: "Đăng nhập" }).click();
  await page.getByRole("button", { name: "Hồ sơ học tập" }).click();
  const style = page.getByLabel("Phong cách hướng dẫn");
  await expect(style).toHaveValue("FRIENDLY_MENTOR");
  await expect(page.getByText("Yesterday I go to work.", { exact: true })).toBeVisible();
  const reply = page.getByRole("main").getByRole("status").filter({ hasText: "Yesterday I went to work." });
  await expect(reply).toBeVisible();
  const initial = await reply.innerText();
  await style.selectOption("CHILL_BUDDY");
  await expect(reply).not.toHaveText(initial);
  const changed = await reply.innerText();
  await page.getByLabel("Mức đùa khi sửa lỗi").selectOption("0");
  await expect(reply).not.toHaveText(changed);
  await expect(reply).toBeVisible();
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(375);
});
