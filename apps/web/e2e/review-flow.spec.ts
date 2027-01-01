import { expect, test } from "@playwright/test";

test("bốn nút chấm không bị thanh điều hướng che ở 375px", async ({ page }, testInfo) => {
  await page.setViewportSize({ width: 375, height: 820 });
  const card = {
    id: crypto.randomUUID(), itemId: crypto.randomUUID(), lemma: "apple", front: "apple", back: "noun",
    meaningVi: "quả táo", kind: "WORD", cardType: "MEANING",
  };
  await page.route("**/bff/api/v1/decks", (route) => route.fulfill({ json: [] }));
  await page.route("**/bff/api/v1/reviews/due", (route) => route.fulfill({
    json: [{ card, intervals: { again: 60, hard: 330, good: 600, easy: 86400 } }],
  }));
  await page.goto("/login?next=%2Flearn");
  await page.getByLabel("Email").fill("an@example.com");
  await page.getByLabel("Mật khẩu").fill("mat-khau-dung");
  await page.getByRole("button", { name: "Đăng nhập", exact: true }).click();
  await page.waitForURL("**/learn");
  await page.getByRole("button", { name: "Ôn tập", exact: true }).click();
  const main = page.getByRole("main");
  await main.getByRole("textbox").fill("aple");
  await main.getByRole("textbox").press("Enter");
  await expect(main.getByText("Thiếu chữ p")).toBeVisible();
  await page.screenshot({ path: testInfo.outputPath("ratings-375.png") });
  for (const rating of [/Again/, /Hard/, /Good/, /Easy/]) {
    const button = main.getByRole("button", { name: rating });
    const uncovered = await button.evaluate((el) => {
      const { left, right, bottom } = el.getBoundingClientRect();
      return el.contains(document.elementFromPoint((left + right) / 2, bottom - 4));
    });
    expect.soft(uncovered, `${rating} nhìn thấy trọn vẹn mà không cần cuộn`).toBe(true);
  }
});
