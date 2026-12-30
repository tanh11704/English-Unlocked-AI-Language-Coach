import { expect, test } from "@playwright/test";

for (const width of [375, 1280]) {
  test(`quản lý bộ thẻ, giữ bản nháp khi mất mạng ở ${width}px`, async ({ page }) => {
    await page.setViewportSize({ width, height: 820 });
    const id = "019b5f1e-0a90-749e-9ee7-b134d52c0d00";
    let deck: Record<string, unknown> | undefined;
    let card: Record<string, unknown> | undefined;
    let firstLoad = true;
    let releaseLoad!: () => void;
    const pending = new Promise<void>((resolve) => { releaseLoad = resolve; });
    let failSave = true;
    await page.route(/\/bff\/api\/v1\/decks(?:\/|$)/, async (route) => {
      const request = route.request();
      const isCard = request.url().includes("/cards");
      if (request.method() === "GET") {
        if (firstLoad) {
          await pending;
          return route.fulfill({ status: 502 });
        }
        return route.fulfill({ json: [isCard ? card : deck].filter(Boolean) });
      }
      if (request.method() === "DELETE") {
        if (isCard) card = undefined;
        else deck = undefined;
        return route.fulfill({ status: 204 });
      }
      if (isCard && failSave) {
        failSave = false;
        return route.abort();
      }
      const data = { ...request.postDataJSON(), id };
      if (isCard) card = { ...data, itemId: id, cardType: "MEANING" };
      else deck = data;
      return route.fulfill({ json: isCard ? card : deck, status: request.method() === "POST" ? 201 : 200 });
    });
    await page.goto("/login?next=%2Flearn");
    await page.getByLabel("Email").fill("an@example.com");
    await page.getByLabel("Mật khẩu").fill("mat-khau-dung");
    const click = (name: string) => page.getByRole("button", { name, exact: true }).click();
    await click("Đăng nhập");
    await page.waitForURL("**/learn");
    await expect(page.getByRole("main").getByRole("status")).toHaveText("Đang tải…");
    releaseLoad();
    await expect(page.getByRole("main").getByRole("alert")).toContainText("Chưa tải được");
    firstLoad = false;
    await click("Thử lại");
    await expect(page.getByText("Chưa có bộ thẻ nào")).toBeVisible();
    await click("Tạo bộ thẻ");
    await page.getByLabel("Tên bộ thẻ").fill("Đồ uống");
    await click("Lưu bộ thẻ");
    await click("Sửa Đồ uống");
    await page.getByLabel("Tên bộ thẻ").fill("Quán cà phê");
    await click("Lưu bộ thẻ");
    await page.getByText("Quán cà phê").click();
    await click("Thêm thẻ");
    await page.getByLabel("Mặt trước").fill("water");
    await page.getByLabel("Mặt sau").fill("nước");
    await page.getByText("Chi tiết bổ sung").click();
    await page.getByLabel("Câu ví dụ").fill("Water, please.");
    await click("Lưu thẻ");
    await expect(page.getByRole("main").getByRole("alert")).toContainText("Chưa lưu được");
    await expect(page.getByLabel("Mặt trước")).toHaveValue("water");
    await click("Lưu thẻ");
    await click("Sửa water");
    await expect(page.getByLabel("Câu ví dụ")).toHaveValue("Water, please.");
    await page.getByLabel("Mặt sau").fill("nước uống");
    await click("Lưu thẻ");
    await expect(page.getByText("nước uống")).toBeVisible();
    await click("Xóa water");
    await click("Xóa");
    await expect(page.getByText("Chưa có thẻ nào")).toBeVisible();
    await click("Tất cả bộ thẻ");
    await click("Xóa Quán cà phê");
    await click("Xóa");
    await expect(page.getByText("Chưa có bộ thẻ nào")).toBeVisible();
  });
}

test("chọn nhiều loại, giữ câu ví dụ chung và chỉ gửi cardTypes khi tạo", async ({ page }) => {
  const id = "019b5f1e-0a90-749e-9ee7-b134d52c0d00";
  const deck = { id, name: "Đồ uống" };
  let cards: Record<string, unknown>[] = [];
  const writes: Record<string, unknown>[] = [];
  await page.route(/\/bff\/api\/v1\/decks(?:\/|$)/, async (route) => {
    const req = route.request();
    if (req.method() === "GET") {
      return route.fulfill({ json: req.url().endsWith("/cards") ? cards : [deck] });
    }
    const data = req.postDataJSON();
    writes.push(data);
    if (req.method() === "POST") {
      cards = data.cardTypes.map((cardType: string) => ({ ...data, id: crypto.randomUUID(), itemId: id, cardType }));
      return route.fulfill({ status: 201, json: cards[0] });
    }
    return route.fulfill({ json: { ...cards[0], ...data } });
  });
  await page.goto("/login?next=%2Flearn");
  await page.getByLabel("Email").fill("an@example.com");
  await page.getByLabel("Mật khẩu").fill("mat-khau-dung");
  const click = (name: string) => page.getByRole("button", { name, exact: true }).click();
  await click("Đăng nhập");
  await page.getByText(deck.name).click();
  await click("Thêm thẻ");
  await page.getByLabel("Mặt trước").fill("water");
  await page.getByLabel("Mặt sau").fill("nước");
  await page.getByRole("checkbox", { name: "Nói" }).check();
  await page.getByRole("checkbox", { name: "Điền từ" }).check();
  await click("Lưu thẻ");
  await expect(page.getByRole("main").getByRole("alert")).toContainText("câu ví dụ");
  expect(writes).toHaveLength(0);
  await page.getByLabel("Câu ví dụ").fill("Water, please.");
  await click("Lưu thẻ");
  await expect(page.getByRole("main").getByRole("listitem")).toHaveCount(3);
  expect(writes[0].cardTypes).toEqual(["MEANING", "SPEAKING", "CLOZE"]);
  await page.getByText("Nghĩa từ", { exact: true }).click();
  await page.getByLabel("Câu ví dụ").fill(" ");
  await click("Lưu thẻ");
  await expect(page.getByRole("main").getByRole("alert")).toContainText("câu ví dụ");
  expect(writes).toHaveLength(1);
  await page.getByLabel("Câu ví dụ").fill("Can I have some water?");
  await click("Lưu thẻ");
  await expect(page.getByRole("main").getByRole("listitem")).toHaveCount(3);
  expect(writes).toHaveLength(2);
  expect(writes[1]).not.toHaveProperty("cardTypes");
});

test("sửa mặt sau giữ CRLF và xác nhận đúng loại thẻ trùng mặt trước", async ({ page }) => {
  const deck = { id: crypto.randomUUID(), name: "Đồ uống" };
  const itemId = crypto.randomUUID();
  const front = "Water,\r\nplease.";
  const cards = ["LISTENING", "SPEAKING"].map((cardType) => ({
    id: crypto.randomUUID(), itemId, front, back: "nước", kind: "WORD", lemma: "water", cardType,
  }));
  await page.route(/\/bff\/api\/v1\/decks(?:\/|$)/, async (route) => {
    const req = route.request();
    if (req.method() === "GET") {
      return route.fulfill({ json: req.url().endsWith("/cards") ? cards : [deck] });
    }
    expect(req.method()).toBe("PUT");
    expect(req.url()).toContain(`/cards/${cards[0].id}`);
    expect(req.postDataJSON()).toMatchObject({ front, back: "Cho tôi nước." });
    Object.assign(cards[0], req.postDataJSON());
    return route.fulfill({ json: cards[0] });
  });
  await page.goto("/login?next=%2Flearn");
  await page.getByLabel("Email").fill("an@example.com");
  await page.getByLabel("Mật khẩu").fill("mat-khau-dung");
  const click = (name: string) => page.getByRole("button", { name, exact: true }).click();
  await click("Đăng nhập");
  await page.getByText(deck.name).click();
  await click("Sửa thẻ Nghe — Water, please.");
  await expect(page.getByLabel("Mặt trước")).toHaveValue("Water,\nplease.");
  await page.getByLabel("Mặt sau").fill("Cho tôi nước.");
  await click("Lưu thẻ");
  await expect(page.getByText("Cho tôi nước.")).toBeVisible();
  await click("Xóa thẻ Nói — Water, please.");
  await expect(page.getByText("Nói", { exact: true })).toBeVisible();
  await expect(page.getByText("Water, please.", { exact: true })).toBeVisible();
  await click("Hủy");
  await expect(page.getByRole("main").getByRole("listitem")).toHaveCount(2);
});
