import { expect, test, type Page } from "@playwright/test";

async function openHome(page: Page, reviews: unknown[], decks: unknown[]) {
  await page.setViewportSize({ width: 375, height: 820 });
  await page.route("**/bff/api/v1/decks", (route) => route.fulfill({ json: decks }));
  await page.route("**/bff/api/v1/reviews/due", (route) => route.fulfill({ json: reviews }));
  await page.goto("/login?next=%2F");
  await page.getByLabel("Email").fill("an@example.com");
  await page.getByLabel("Mật khẩu").fill("mat-khau-dung");
  await page.getByRole("button", { name: "Đăng nhập", exact: true }).click();
  await expect(page.getByRole("heading", { level: 1 })).toHaveText("Trang chủ");
}

test("Trang chủ: một lần chạm là vào thẻ đến hạn", async ({ page }, testInfo) => {
  const card = {
    id: crypto.randomUUID(), itemId: crypto.randomUUID(), lemma: "apple", front: "apple", back: "noun",
    meaningVi: "quả táo", kind: "WORD", cardType: "MEANING",
  };
  await openHome(page, [{ card, intervals: { again: 60, hard: 330, good: 600, easy: 86400 } }],
    [{ id: crypto.randomUUID(), name: "Trái cây" }]);
  const start = page.getByRole("main").getByRole("link", { name: "Ôn tập", exact: true });
  await expect(start).toBeVisible();
  await page.screenshot({ path: testInfo.outputPath("home-375.png") });
  await start.click();
  await expect(page.getByRole("main").getByText("quả táo")).toBeVisible();
});

test("Trang chủ: một lần chạm là đặt tên được bộ thẻ đầu tiên", async ({ page }) => {
  await openHome(page, [], []);
  await page.getByRole("main").getByRole("link", { name: "Tạo bộ thẻ đầu tiên" }).click({ timeout: 5000 });
  await expect(page.getByRole("textbox", { name: "Tên bộ thẻ" })).toBeVisible();
});

test("Trang chủ: tải lại hoặc quay lại sau khi hủy tạo bộ thẻ thì thấy danh sách", async ({ page }) => {
  await openHome(page, [], []);
  await page.getByRole("main").getByRole("link", { name: "Tạo bộ thẻ đầu tiên" }).click();
  await page.getByRole("button", { name: "Hủy" }).click();
  await expect(page.getByText("Chưa có bộ thẻ nào")).toBeVisible();
  await page.reload();
  await expect(page.getByText("Chưa có bộ thẻ nào")).toBeVisible();
  await page.getByRole("link", { name: "Tiến độ" }).click();
  await expect(page).toHaveURL(/\/progress$/);
  await page.goBack();
  await expect(page.getByText("Chưa có bộ thẻ nào")).toBeVisible();
});
