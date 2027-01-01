import { expect, test } from "@playwright/test";

for (const width of [375, 1280]) {
  test(`gõ đáp án, đổi rating và thử lại ở ${width}px`, async ({ page }, testInfo) => {
    await page.setViewportSize({ width, height: 820 });
    const attempts: Record<string, string>[] = [];
    const queue = ["apple", "book"].map((lemma, i) => ({
      card: {
        id: crypto.randomUUID(), itemId: crypto.randomUUID(), lemma, front: lemma, back: "noun",
        meaningVi: i ? "quyển sách" : "quả táo", kind: "WORD", cardType: "MEANING",
      },
      intervals: { again: 60, hard: 330, good: 600, easy: 86400 },
    }));
    await page.route("**/bff/api/v1/decks", (route) => route.fulfill({ json: [] }));
    await page.route("**/bff/api/v1/reviews/due", (route) => route.fulfill({ json: queue }));
    await page.route("**/bff/api/v1/reviews", (route) => {
      attempts.push(route.request().postDataJSON());
      return attempts.length === 1 ? route.abort() : route.fulfill({ json: {} });
    });
    await page.goto("/login?next=%2Flearn");
    await page.getByLabel("Email").fill("an@example.com");
    await page.getByLabel("Mật khẩu").fill("mat-khau-dung");
    const click = (name: string) => page.getByRole("button", { name, exact: true }).click();
    await click("Đăng nhập");
    await page.waitForURL("**/learn");
    await click("Ôn tập");
    const main = page.getByRole("main");
    await expect(main.getByText("quả táo")).toBeVisible();
    const input = main.getByRole("textbox");
    await input.pressSequentially(" aple ");
    await expect(input).toHaveValue(" aple ");
    await expect(main.getByText("apple")).toHaveCount(0);
    await input.press("Enter");
    await expect(main.getByText("Gợi ý: Nhớ nhưng khó (Hard)")).toBeVisible();
    await expect(main.locator("ins")).toHaveText("p");
    expect(attempts).toHaveLength(0);
    expect(await main.evaluate((el) => el.scrollWidth <= el.clientWidth)).toBe(true);
    await page.screenshot({ path: testInfo.outputPath("typing.png"), fullPage: true });
    await page.keyboard.press("3");
    await expect(main.getByRole("alert")).toContainText("Chưa lưu được");
    await expect(main.getByText("Thiếu chữ p")).toBeVisible();
    await click("Thử lại");
    await expect(main.getByText("quyển sách")).toBeVisible();
    await expect(input).toHaveValue("");
    expect(attempts).toEqual([{
      rating: "GOOD", cardId: queue[0].card.id, clientReviewId: expect.any(String),
    }, attempts[0]]);
  });
}
