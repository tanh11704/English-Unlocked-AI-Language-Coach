import { expect, test } from "@playwright/test";

test("JWT bị từ chối thì gọi refresh một lần và tải lại hồ sơ qua BFF", async ({ page, context }) => {
  await page.goto("/login?next=%2Flearn");
  await page.getByLabel("Email").fill("an@example.com");
  await page.getByLabel("Mật khẩu").fill("mat-khau-dung");
  await page.getByRole("button", { name: "Đăng nhập" }).click();
  await expect(page).toHaveURL(/\/learn$/);
  const access = (await context.cookies()).find((item) => item.name === "eu_access");
  if (!access) throw new Error("Thiếu cookie sau đăng nhập");
  await context.addCookies([{ ...access, value: "expired" }]);

  const requests: string[] = [];
  page.on("request", (request) => {
    const path = new URL(request.url()).pathname;
    if (path.startsWith("/bff/")) requests.push(request.method() + " " + path);
  });
  await page.goto("/profile");
  await expect(page.getByText("An", { exact: true })).toBeVisible();
  expect(requests).toEqual(["GET /bff/api/v1/me", "POST /bff/auth/refresh", "GET /bff/api/v1/me"]);
});

test("refresh hết hạn khi điều hướng thì về login và giữ next", async ({ page, context, baseURL }) => {
  await context.addCookies([{
    name: "eu_refresh", value: "expired", domain: new URL(baseURL!).hostname, path: "/bff/auth", httpOnly: true,
  }]);
  await page.goto("/profile?from=learn");
  await expect(page).toHaveURL(/\/login\?next=%2Fprofile%3Ffrom%3Dlearn$/);
  await expect(page.getByLabel("Email")).toBeVisible();
  expect((await context.cookies()).map((item) => item.name)).not.toContain("eu_refresh");
});
