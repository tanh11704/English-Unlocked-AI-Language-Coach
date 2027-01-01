import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { NextIntlClientProvider } from "next-intl";
import { afterEach, expect, it, vi } from "vitest";
import { json, mockFetch } from "@/test/fetchMock";
import messages from "../../../../messages/vi.json";
import { Vocabulary } from "./Vocabulary";

afterEach(() => vi.unstubAllGlobals());

const deck = { id: crypto.randomUUID(), name: "Đồ uống" };

async function openEditor() {
  mockFetch(json(200, [deck]), json(200, []));
  render(<NextIntlClientProvider locale="vi" messages={messages}><Vocabulary /></NextIntlClientProvider>);
  const user = userEvent.setup();
  await user.click(await screen.findByText(deck.name));
  await user.click(await screen.findByRole("button", { name: "Thêm thẻ" }));
  return user;
}

const front = () => screen.queryByRole("textbox", { name: "Mặt trước" });
const cancel = () => screen.getByRole("button", { name: "Hủy" });

it("hỏi trước khi bỏ thẻ đang nhập và giữ nguyên nội dung khi tiếp tục sửa", async () => {
  const user = await openEditor();
  await user.type(front()!, "water");
  await user.click(cancel());
  const dialog = await screen.findByRole("alertdialog", { name: "Bỏ thay đổi chưa lưu?" });
  expect(dialog).toHaveAccessibleDescription("Nội dung bạn vừa nhập sẽ không được lưu.");
  await user.click(within(dialog).getByRole("button", { name: "Tiếp tục sửa" }));
  expect(screen.queryByRole("alertdialog")).not.toBeInTheDocument();
  expect(front()).toHaveValue("water");
  await user.click(cancel());
  await user.click(await screen.findByRole("button", { name: "Bỏ thay đổi" }));
  expect(front()).not.toBeInTheDocument();
});

it("chưa sửa gì thì Hủy đóng ngay, không hỏi", async () => {
  const user = await openEditor();
  await user.click(cancel());
  expect(screen.queryByRole("alertdialog")).not.toBeInTheDocument();
  expect(front()).not.toBeInTheDocument();
});
