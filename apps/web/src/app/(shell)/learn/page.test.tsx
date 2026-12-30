import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { NextIntlClientProvider } from "next-intl";
import { afterEach, expect, it, vi } from "vitest";
import messages from "../../../../messages/vi.json";
import { calledRequest, json, mockFetch } from "@/test/fetchMock";
import LearnPage from "./page";

vi.mock("next-intl/server", () => ({ getLocale: async () => "vi" }));
vi.mock("next/navigation", () => ({ useRouter: () => ({ refresh: vi.fn() }) }));

afterEach(() => vi.unstubAllGlobals());

const deck = { id: "fb539af9-6119-41b0-849f-42dd50f39591", name: "Đồ uống" };

async function openLearn() {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  render(
    <NextIntlClientProvider locale="vi" messages={messages}>
      <QueryClientProvider client={client}>{await LearnPage()}</QueryClientProvider>
    </NextIntlClientProvider>,
  );
  return userEvent.setup();
}

it("tạo bộ thẻ từ tab Học và hiển thị tên đã lưu", async () => {
  const fetchFn = mockFetch(json(200, []), json(201, deck), json(200, [deck]));
  const user = await openLearn();
  await user.click(await screen.findByRole("button", { name: "Tạo bộ thẻ" }));
  await user.type(screen.getByRole("textbox", { name: "Tên bộ thẻ" }), deck.name);
  await user.click(screen.getByRole("button", { name: "Lưu bộ thẻ" }));
  expect(await screen.findByText(deck.name)).toBeVisible();
  const request = calledRequest(fetchFn, 1);
  expect(request.method).toBe("POST");
  expect(new URL(request.url).pathname).toBe("/bff/api/v1/decks");
  expect(await request.json()).toMatchObject({ name: deck.name });
});

it("mở bộ thẻ và lưu thẻ nghĩa không có mẹo ghi nhớ", async () => {
  const card = {
    id: "16898b66-d7e4-40c9-9088-3679aab57e95", itemId: "0adb2880-b3d4-407a-8fc8-1643333ece84",
    front: "water", back: "nước", kind: "WORD", lemma: "water", cardType: "MEANING",
  };
  const fetchFn = mockFetch(json(200, [deck]), json(200, []), json(201, card), json(200, [card]));
  const user = await openLearn();
  await user.click(await screen.findByText(deck.name));
  await user.click(await screen.findByRole("button", { name: "Thêm thẻ" }));
  await user.type(screen.getByRole("textbox", { name: "Mặt trước" }), card.front);
  await user.type(screen.getByRole("textbox", { name: "Mặt sau" }), card.back);
  await user.click(screen.getByRole("button", { name: "Lưu thẻ" }));
  expect(await screen.findByText(card.front)).toBeVisible();
  const request = calledRequest(fetchFn, 2);
  expect(request.method).toBe("POST");
  expect(new URL(request.url).pathname).toBe(`/bff/api/v1/decks/${deck.id}/cards`);
  expect(await request.json()).toMatchObject({ front: "water", back: "nước", lemma: "water", kind: "WORD" });
});

const item = {
  itemId: "0adb2880-b3d4-407a-8fc8-1643333ece84",
  front: "water", back: "nước", kind: "WORD", lemma: "water",
};

async function startCard() {
  const user = await openLearn();
  await user.click(await screen.findByText(deck.name));
  await user.click(await screen.findByRole("button", { name: "Thêm thẻ" }));
  await user.type(screen.getByRole("textbox", { name: "Mặt trước" }), item.front);
  await user.type(screen.getByRole("textbox", { name: "Mặt sau" }), item.back);
  return user;
}

const choice = (name: string) => screen.getByRole("checkbox", { name });

it("AC2 chỉ gửi các loại đã chọn theo thứ tự, không tự thêm nghĩa", async () => {
  const cards = ["SPEAKING", "LISTENING"].map((cardType) => ({ ...item, cardType, id: crypto.randomUUID() }));
  const fetchFn = mockFetch(json(200, [deck]), json(200, []), json(201, cards[0]), json(200, cards));
  const user = await startCard();
  expect(choice("Nghĩa từ")).toBeChecked();
  await user.click(choice("Nói"));
  await user.click(choice("Nghe"));
  await user.click(choice("Nghĩa từ"));
  await user.click(screen.getByRole("button", { name: "Lưu thẻ" }));
  expect(await screen.findAllByRole("listitem")).toHaveLength(2);
  expect(await calledRequest(fetchFn, 2).json()).toMatchObject({ cardTypes: ["SPEAKING", "LISTENING"] });
  expect(screen.queryByText("Nghĩa từ")).not.toBeInTheDocument();
});

it("AC2 tạo bốn loại bằng một POST và tải lại cả nhóm", async () => {
  const example = "Can I have some water?";
  const cardTypes = ["MEANING", "CLOZE", "LISTENING", "SPEAKING"];
  const cards = cardTypes.map((cardType) => ({ ...item, example, cardType, id: crypto.randomUUID() }));
  const fetchFn = mockFetch(json(200, [deck]), json(200, []), json(201, cards[0]), json(200, cards));
  const user = await startCard();
  for (const label of ["Điền từ", "Nghe", "Nói"]) await user.click(choice(label));
  const field = screen.getByLabelText("Câu ví dụ");
  if (!field.closest("details")?.open && field.closest("details")) {
    await user.click(screen.getByText("Chi tiết bổ sung"));
  }
  await user.type(field, example);
  await user.click(screen.getByRole("button", { name: "Lưu thẻ" }));
  expect(await screen.findAllByRole("listitem")).toHaveLength(4);
  for (const label of ["Nghĩa từ", "Điền từ", "Nghe", "Nói"]) expect(screen.getByText(label)).toBeVisible();
  expect(fetchFn).toHaveBeenCalledTimes(4);
  const post = calledRequest(fetchFn, 2);
  expect(post.method).toBe("POST");
  expect(await post.json()).toMatchObject({ cardTypes, example });
  expect(calledRequest(fetchFn, 3).method).toBe("GET");
});

it("AC2 chặn lưu cả nhóm khi chọn Điền từ mà thiếu câu ví dụ", async () => {
  const fetchFn = mockFetch(json(200, [deck]), json(200, []));
  const user = await startCard();
  await user.click(choice("Điền từ"));
  await user.click(screen.getByRole("button", { name: "Lưu thẻ" }));
  expect(await screen.findByRole("alert")).toHaveTextContent(/câu ví dụ/i);
  expect(fetchFn).toHaveBeenCalledTimes(2);
  expect(screen.getByLabelText("Mặt trước")).toHaveValue("water");
});

it("AC2 báo thẻ Nghe chưa có âm thanh khi mở bộ thẻ", async () => {
  mockFetch(json(200, [deck]), json(200, [{ ...item, id: crypto.randomUUID(), cardType: "LISTENING" }]));
  const user = await openLearn();
  await user.click(await screen.findByText(deck.name));
  expect(await screen.findByText("Nghe")).toBeVisible();
  expect(screen.getByText(/chưa có âm thanh/i)).toBeVisible();
});

it("Regression xuống dòng ở mặt trước được giữ khi chỉ sửa mặt sau", async () => {
  const card = { ...item, id: crypto.randomUUID(), cardType: "MEANING", front: "Water,\nplease." };
  const edited = { ...card, back: "Cho tôi nước." };
  const fetchFn = mockFetch(json(200, [deck]), json(200, [card]), json(200, edited), json(200, [edited]));
  const user = await openLearn();
  await user.click(await screen.findByText(deck.name));
  await user.click(await screen.findByText("Nghĩa từ"));
  const back = screen.getByLabelText("Mặt sau");
  await user.clear(back);
  await user.type(back, edited.back);
  await user.click(screen.getByRole("button", { name: "Lưu thẻ" }));
  expect(await screen.findByText(edited.back)).toBeVisible();
  const request = calledRequest(fetchFn, 2);
  expect(request.method).toBe("PUT");
  expect(await request.json()).toMatchObject({ front: card.front, back: edited.back });
});

async function openSiblingCards() {
  const cards = ["LISTENING", "SPEAKING"].map((cardType) => ({ ...item, cardType, id: crypto.randomUUID() }));
  mockFetch(json(200, [deck]), json(200, cards));
  const user = await openLearn();
  await user.click(await screen.findByText(deck.name));
  const rows = await screen.findAllByRole("listitem");
  expect(rows).toHaveLength(2);
  return { user, listening: within(rows[0]), speaking: within(rows[1]) };
}

it.each([["sửa", "Sửa"], ["xóa", "Xóa"]])("Regression %s phân biệt hai thẻ cùng mặt trước", async (_, action) => {
  const { listening, speaking } = await openSiblingCards();
  for (const [row, type] of [[listening, "Nghe"], [speaking, "Nói"]] as const) {
    const button = row.getByRole("button", { name: new RegExp("^" + action) });
    expect(button).toHaveAccessibleName(/water/);
    expect(button).toHaveAccessibleName(new RegExp(type, "i"));
  }
});

it("Regression xác nhận xóa nêu đúng loại thẻ và mặt trước", async () => {
  const { user, listening } = await openSiblingCards();
  await user.click(listening.getByRole("button", { name: /^Xóa/ }));
  expect(screen.getByRole("button", { name: "Xóa" })).toBeVisible();
  expect(screen.getByText(/water/)).toBeVisible();
  expect(screen.getByText(/nghe/i)).toBeVisible();
  expect(screen.queryByText(/nói/i)).not.toBeInTheDocument();
});
