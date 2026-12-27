import { expect, test } from "@playwright/test";

for (const width of [375, 1280]) {
  test(`hồ sơ học tập giữ bản nháp và đọc lại lựa chọn ở ${width}px`, async ({ page }) => {
    await page.setViewportSize({ width, height: 820 });
    let stored: unknown;
    let releaseLoad!: () => void;
    const loading = new Promise<void>((resolve) => { releaseLoad = resolve; });
    let firstLoad = true;
    let firstSave = true;
    await page.route("**/bff/api/v1/me/learner-profile", async (route) => {
      if (route.request().method() === "PUT") {
        if (firstSave) {
          firstSave = false;
          return route.abort();
        }
        stored = route.request().postDataJSON();
      } else if (firstLoad) {
        firstLoad = false;
        await loading;
        return route.fulfill({ status: 502 });
      }
      return route.fulfill(stored ? { json: stored } : { status: 204 });
    });
    await page.goto("/login?next=%2Fprofile");
    await page.getByLabel("Email").fill("an@example.com");
    await page.getByLabel("Mật khẩu").fill("mat-khau-dung");
    await page.getByRole("button", { name: "Đăng nhập" }).click();
    const open = page.getByRole("button", { name: "Hồ sơ học tập" });
    await open.click();
    await expect(page.getByRole("button", { name: "Đang tải hồ sơ học tập…" })).toBeDisabled();
    releaseLoad();
    await page.getByRole("button", { name: "Thử lại" }).click();
    await page.getByLabel("Giao tiếp hằng ngày").check();
    await page.getByLabel("Phỏng vấn xin việc").check();
    const minutes = page.getByLabel("Số phút mỗi ngày");
    await page.getByRole("button", { name: "60" }).click();
    await expect(minutes).toHaveValue("60");
    const save = page.getByRole("button", { name: "Lưu hồ sơ" });
    await minutes.fill("4");
    await save.click();
    await expect(page.getByRole("main").getByRole("alert")).toContainText("240");
    await minutes.fill("25");
    await page.getByLabel("Nghề nghiệp").fill("Developer");
    await page.getByLabel("Công nghệ sử dụng").fill("Kotlin, Swift");
    await page.getByLabel("Giọng tham chiếu").selectOption("en-GB");
    await save.click();
    await expect(page.getByRole("main").getByRole("alert")).toContainText("Chưa lưu được");
    await save.click();
    await expect(page.getByText("Đã lưu hồ sơ học tập.")).toBeVisible();
    expect(stored).toEqual({
      goals: ["CONVERSATION", "INTERVIEW"], dailyMinutes: 25, profession: "Developer",
      techStack: ["Kotlin", "Swift"], sourceLanguage: "vi", targetLanguage: "en", locale: "en-GB",
    });
    await page.reload();
    await open.click();
    await expect(minutes).toHaveValue("25");
    await expect(page.getByLabel("Giọng tham chiếu")).toHaveValue("en-GB");
    await expect(page.getByLabel("Phỏng vấn xin việc")).toBeChecked();
    expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(width);
  });
}
