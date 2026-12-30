import { expect, test } from "@playwright/test";

for (const width of [375, 1280]) {
  test(`ôn thẻ bằng bàn phím và gửi lại cùng lượt khi mất mạng ở ${width}px`, async ({ page }, testInfo) => {
    await page.setViewportSize({ width, height: 820 });
    const card = {
      id: "16898b66-d7e4-40c9-9088-3679aab57e95", itemId: "0adb2880-b3d4-407a-8fc8-1643333ece84",
      front: "water", back: "nước", kind: "WORD", lemma: "water", cardType: "MEANING",
    };
    const attempts: Record<string, string>[] = [];
    let resume!: () => void;
    const loading = new Promise<void>((resolve) => { resume = resolve; });
    await page.route("**/bff/api/v1/decks", (route) => route.fulfill({ json: [] }));
    await page.route("**/bff/api/v1/reviews/due", async (route) => {
      await loading;
      await route.fulfill({ json: attempts.length ? [] : [
        { card, intervals: { again: 60, hard: 330, good: 600, easy: 15 * 86400 } },
      ] });
    });
    await page.route("**/bff/api/v1/reviews", async (route) => {
      const input = route.request().postDataJSON();
      attempts.push(input);
      if (attempts.length === 1) return route.abort();
      await route.fulfill({ json: {
        cardId: card.id, clientReviewId: input.clientReviewId, reviewedAt: "2026-01-01T00:00:00Z",
        due: "2026-01-01T00:10:00Z", state: "LEARNING", difficulty: 2.1, stability: 3.173,
        retrievabilityBefore: 0,
      } });
    });
    await page.goto("/login?next=%2Flearn");
    await page.getByLabel("Email").fill("an@example.com");
    await page.getByLabel("Mật khẩu").fill("mat-khau-dung");
    const click = (name: string) => page.getByRole("button", { name, exact: true }).click();
    await click("Đăng nhập");
    await page.waitForURL("**/learn");
    await click("Ôn tập");
    const main = page.getByRole("main");
    await expect(main.getByRole("status")).toHaveText("Đang tải…");
    resume();
    await expect(main.getByText(card.front)).toBeVisible();
    await expect(main.getByText(card.back)).toHaveCount(0);
    await page.keyboard.press("Space");
    await expect(main.getByText(card.back)).toBeVisible();
    await expect(main.getByRole("button", { name: /Hard.*5 phút 30 giây/ })).toBeVisible();
    expect(await main.evaluate((el) => el.scrollWidth <= el.clientWidth)).toBe(true);
    await page.screenshot({ path: testInfo.outputPath("ratings.png"), fullPage: true });
    await page.keyboard.press("3");
    await expect(main.getByRole("alert")).toContainText("Chưa lưu được");
    await click("Thử lại");
    await expect(main.getByRole("status")).toContainText("Đã ôn hết thẻ đến hạn");
    expect(attempts).toHaveLength(2);
    expect(attempts[0]).toMatchObject({ cardId: card.id, rating: "GOOD", clientReviewId: expect.any(String) });
    expect(attempts[1]).toEqual(attempts[0]);
  });

  test(`đổi mục tiêu ghi nhớ, giữ lựa chọn khi lỗi và cập nhật khoảng ôn ở ${width}px`, async ({ page }, testInfo) => {
    await page.setViewportSize({ width, height: 820 });
    const card = {
      id: "16898b66-d7e4-40c9-9088-3679aab57e95", itemId: "0adb2880-b3d4-407a-8fc8-1643333ece84",
      front: "water", back: "nước", kind: "WORD", lemma: "water", cardType: "MEANING",
    };
    let retention = 0.90;
    const attempts: { desiredRetention: number }[] = [];
    let resumeSettings!: () => void;
    const settingsLoading = new Promise<void>((resolve) => { resumeSettings = resolve; });
    await page.route("**/bff/api/v1/decks", (route) => route.fulfill({ json: [] }));
    await page.route("**/bff/api/v1/reviews/due", async (route) => {
      const days = retention === 0.97 ? 4 : retention === 0.80 ? 37 : 15;
      await route.fulfill({ json: [
        { card, intervals: { again: 60, hard: 330, good: 600, easy: days * 86400 } },
      ] });
    });
    await page.route("**/bff/api/v1/me/review-settings", async (route) => {
      if (route.request().method() === "GET") {
        await settingsLoading;
        return route.fulfill({ json: { desiredRetention: retention } });
      }
      const body = route.request().postDataJSON() as { desiredRetention: number };
      attempts.push(body);
      if (attempts.length === 1) return route.abort();
      retention = body.desiredRetention;
      await route.fulfill({ json: { desiredRetention: retention } });
    });
    await page.goto("/login?next=%2Flearn");
    await page.getByLabel("Email").fill("an@example.com");
    await page.getByLabel("Mật khẩu").fill("mat-khau-dung");
    const click = (name: string) => page.getByRole("button", { name, exact: true }).click();
    await click("Đăng nhập");
    await page.waitForURL("**/learn");
    await click("Ôn tập");
    const main = page.getByRole("main");
    await expect(main.getByText(card.front)).toBeVisible();
    await click("Cài đặt ôn tập");
    await expect(main.getByRole("status")).toHaveText("Đang tải…");
    resumeSettings();
    const select = main.getByRole("combobox", { name: "Mục tiêu ghi nhớ" });
    await expect(select.locator("option:checked")).toHaveText("90%");
    await select.selectOption({ label: "80%" });
    expect(await main.evaluate((el) => el.scrollWidth <= el.clientWidth)).toBe(true);
    await page.screenshot({ path: testInfo.outputPath("review-settings.png"), fullPage: true });
    await click("Lưu");
    await expect(main.getByRole("alert")).toContainText("Chưa lưu được cài đặt ôn tập");
    await expect(select.locator("option:checked")).toHaveText("80%");
    await click("Lưu");
    await click("Xem đáp án");
    await expect(main.getByRole("button", { name: /Easy.*37 ngày/ })).toBeVisible();
    expect(await main.evaluate((el) => el.scrollWidth <= el.clientWidth)).toBe(true);
    await click("Cài đặt ôn tập");
    await expect(select.locator("option:checked")).toHaveText("80%");
    await select.selectOption({ label: "97%" });
    await click("Lưu");
    await click("Xem đáp án");
    await expect(main.getByRole("button", { name: /Easy.*4 ngày/ })).toBeVisible();
    expect(attempts).toEqual([
      { desiredRetention: 0.80 },
      { desiredRetention: 0.80 },
      { desiredRetention: 0.97 },
    ]);
  });
}
