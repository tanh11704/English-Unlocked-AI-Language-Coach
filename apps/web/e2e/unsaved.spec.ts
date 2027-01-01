import { expect, test, type Page } from "@playwright/test";

const deck = { id: "019b5f1e-0a90-749e-9ee7-b134d52c0d00", name: "Đồ uống" };

async function login(page: Page, path: string) {
  await page.setViewportSize({ width: 375, height: 820 });
  let profile: unknown;
  let interests: unknown;
  await page.route("**/bff/api/v1/me/learner-profile", (route) => {
    if (route.request().method() === "PUT") profile = route.request().postDataJSON();
    return route.fulfill(profile ? { json: profile } : { status: 204 });
  });
  await page.route("**/bff/api/v1/me/interests", (route) => {
    if (route.request().method() === "PUT") interests = route.request().postDataJSON();
    return route.fulfill(interests ? { json: interests } : { status: 204 });
  });
  await page.route(/\/bff\/api\/v1\/decks(?:\/|$)/, (route) =>
    route.fulfill({ json: route.request().url().endsWith("/cards") ? [] : [deck] }));
  await page.route("**/bff/api/v1/reviews/due", (route) => route.fulfill({ json: [] }));
  await page.goto(`/login?next=${encodeURIComponent(path)}`);
  await page.getByLabel("Email").fill("an@example.com");
  await page.getByLabel("Mật khẩu").fill("mat-khau-dung");
  await page.getByRole("button", { name: "Đăng nhập", exact: true }).click();
  await page.waitForURL(`**${path}`);
}

const tab = (page: Page, name: string) =>
  page.getByRole("navigation", { name: "Điều hướng chính" }).getByRole("link", { name, exact: true });

/** Đổi tab khi đang sửa: lần đầu ở lại với nội dung còn nguyên, lần sau mới bỏ. */
async function expectGuarded(page: Page, path: string, kept: () => Promise<void>) {
  const dialog = page.getByRole("alertdialog", { name: "Bỏ thay đổi chưa lưu?" });
  await tab(page, "Tiến độ").click();
  await expect(dialog).toBeVisible();
  await dialog.getByRole("button", { name: "Tiếp tục sửa" }).click();
  await expect(dialog).toHaveCount(0);
  await expect(page).toHaveURL(new RegExp(`${path}$`));
  await kept();
  await tab(page, "Tiến độ").click();
  await dialog.getByRole("button", { name: "Bỏ thay đổi" }).click();
  await expect(page).toHaveURL(/\/progress$/);
}

test("rời Hồ sơ học tập khi chưa lưu", async ({ page }) => {
  await login(page, "/profile");
  await page.getByRole("button", { name: "Hồ sơ học tập" }).click();
  const level = page.getByLabel("Mức đùa khi sửa lỗi");
  await level.selectOption("3");
  await expectGuarded(page, "/profile", () => expect(level).toHaveValue("3"));
});

test("rời Hồ sơ học tập khi chỉ đổi số phút bằng nút", async ({ page }) => {
  await login(page, "/profile");
  await page.getByRole("button", { name: "Hồ sơ học tập" }).click();
  await page.getByRole("button", { name: "60" }).click();
  await expectGuarded(page, "/profile", () => expect(page.getByLabel("Số phút mỗi ngày")).toHaveValue("60"));
});

test("rời Chủ đề quan tâm khi chưa lưu", async ({ page }) => {
  await login(page, "/profile");
  await page.getByRole("button", { name: "Chủ đề quan tâm" }).click();
  const custom = page.getByLabel("Chủ đề riêng", { exact: true });
  await custom.fill("Nuôi mèo");
  await expectGuarded(page, "/profile", () => expect(custom).toHaveValue("Nuôi mèo"));
});

test("đổi tab khi đang nhập thẻ", async ({ page }) => {
  await login(page, "/learn");
  await page.getByText(deck.name).click();
  await page.getByRole("button", { name: "Thêm thẻ", exact: true }).click();
  const front = page.getByLabel("Mặt trước");
  await front.fill("water");
  await expectGuarded(page, "/learn", () => expect(front).toHaveValue("water"));
});

test("tải lại trang khi chưa lưu thì trình duyệt hỏi, lưu xong thì không hỏi", async ({ page }) => {
  const asked: string[] = [];
  page.on("dialog", async (dialog) => { asked.push(dialog.type()); await dialog.accept(); });
  await login(page, "/profile");
  const open = page.getByRole("button", { name: "Chủ đề quan tâm" });
  await open.click();
  const custom = page.getByLabel("Chủ đề riêng", { exact: true });
  await custom.click();
  await custom.pressSequentially("Cats");
  await page.reload();
  expect(asked).toEqual(["beforeunload"]);
  await open.click();
  await custom.click();
  await custom.pressSequentially("Cats");
  await page.getByRole("button", { name: "Lưu chủ đề" }).click();
  await expect(page.getByText(/Đã lưu chủ đề/)).toBeVisible();
  await tab(page, "Tiến độ").click();
  await expect(page).toHaveURL(/\/progress$/);
  await expect(page.getByRole("alertdialog")).toHaveCount(0);
  expect(asked).toHaveLength(1);
});

test("hai form cùng chưa lưu thì chỉ hỏi một lần", async ({ page }, testInfo) => {
  await login(page, "/profile");
  await page.getByRole("button", { name: "Hồ sơ học tập" }).click();
  await page.getByLabel("Mức đùa khi sửa lỗi").selectOption("3");
  await page.getByRole("button", { name: "Chủ đề quan tâm" }).click();
  await page.getByLabel("Chủ đề riêng", { exact: true }).fill("Nuôi mèo");
  await tab(page, "Tiến độ").click();
  await expect(page.getByRole("alertdialog")).toHaveCount(1);
  await page.screenshot({ path: testInfo.outputPath("unsaved-375.png") });
  await page.getByRole("button", { name: "Bỏ thay đổi" }).click();
  await expect(page).toHaveURL(/\/progress$/);
});

async function editInterests(page: Page) {
  await page.getByRole("button", { name: "Chủ đề quan tâm" }).click();
  const custom = page.getByLabel("Chủ đề riêng", { exact: true });
  await custom.click();
  await custom.pressSequentially("Cats");
  return custom;
}

test("đăng xuất khi chưa lưu: hỏi trước khi xóa phiên, đồng ý thì về thẳng đăng nhập", async ({ page, context }) => {
  // Người học chọn ở lại nếu trình duyệt hỏi, nên phiên đã xóa mà còn hỏi sẽ kẹt lại hồ sơ.
  page.on("dialog", (dialog) => dialog.dismiss());
  await login(page, "/profile");
  const custom = await editInterests(page);
  const logout = page.getByRole("button", { name: "Đăng xuất", exact: true });
  await logout.click();
  const dialog = page.getByRole("alertdialog");
  await expect.soft(dialog).toBeVisible();
  if (await dialog.isVisible()) {
    await dialog.getByRole("button", { name: "Tiếp tục sửa" }).click();
    await expect(custom).toHaveValue("Cats");
    expect((await context.cookies()).map((item) => item.name)).toContain("eu_access");
    await logout.click();
    await dialog.getByRole("button", { name: "Bỏ thay đổi" }).click();
  }
  await expect(page).toHaveURL(/\/login$/);
});

test("đăng xuất ở tab khác: tab đang sửa dở vẫn rời hồ sơ", async ({ page, context }) => {
  page.on("dialog", (dialog) => dialog.dismiss());
  await login(page, "/profile");
  await editInterests(page);
  const other = await context.newPage();
  await other.goto("/profile");
  await other.getByRole("button", { name: "Đăng xuất", exact: true }).click();
  await expect(other).toHaveURL(/\/login$/);
  await expect(page).toHaveURL(/\/login$/);
});
