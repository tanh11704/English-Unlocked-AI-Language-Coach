import { act, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import en from "../../../messages/en.json";
import { busy, denied, failWith, fakeStream, installMedia } from "@/test/mediaFakes";
import { renderWithIntl } from "@/test/renderWithIntl";
import { MicCheck } from "./MicCheck";

function user() {
  return userEvent.setup({ advanceTimers: vi.advanceTimersByTime });
}

async function toReady() {
  await user().click(screen.getByRole("button", { name: "Cho phép micro" }));
  await screen.findByRole("button", { name: "Bắt đầu ghi" });
}

describe("MicCheck", () => {
  beforeEach(() => vi.useFakeTimers({ shouldAdvanceTime: true }));
  afterEach(() => {
    vi.useRealTimers();
    vi.unstubAllGlobals();
  });

  it("giới thiệu: nói rõ bản ghi chỉ ở trên máy trước khi xin quyền", () => {
    const media = installMedia({ getUserMedia: async () => fakeStream().stream });
    renderWithIntl(<MicCheck />);

    expect(screen.getByText(/chỉ ở trên máy bạn, không gửi đi đâu/)).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Cho phép micro" })).toBeInTheDocument();
    expect(media.getUserMedia).not.toHaveBeenCalled();
  });

  it("chưa hỗ trợ: không đổ lỗi cho người học, không có nút ghi hay xin quyền", () => {
    const media = installMedia({ supported: false, getUserMedia: async () => fakeStream().stream });
    renderWithIntl(<MicCheck />);

    expect(screen.getByRole("heading", { name: "Chưa ghi âm được trên thiết bị này" })).toBeInTheDocument();
    expect(screen.getByText(/không phải lỗi của bạn/)).toBeInTheDocument();
    expect(screen.queryByRole("button")).toBeNull();
    expect(screen.queryByText(/chrome|safari|firefox/i)).toBeNull();
    expect(media.getUserMedia).not.toHaveBeenCalled();
  });

  it("bị từ chối: hướng dẫn bật lại và Thử lại, không có lối gõ chữ", async () => {
    installMedia({ getUserMedia: denied });
    renderWithIntl(<MicCheck />);

    await user().click(screen.getByRole("button", { name: "Cho phép micro" }));

    expect(await screen.findByRole("heading", { name: "Micro đang tắt" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Thử lại" })).toBeInTheDocument();
    expect(screen.getByText("Bạn vẫn có thể xem các phần khác của ứng dụng.")).toBeInTheDocument();
    expect(screen.queryByText(/gõ chữ/i)).toBeNull();
  });

  it("micro bận: nói rõ có thể ứng dụng khác đang dùng, focus vào Thử lại, không nói micro đang tắt", async () => {
    installMedia({ getUserMedia: busy });
    renderWithIntl(<MicCheck />);
    await user().click(screen.getByRole("button", { name: "Cho phép micro" }));

    expect(await screen.findByRole("heading", { name: "Chưa dùng được micro" })).toBeInTheDocument();
    expect(screen.getByText("Có thể ứng dụng khác đang dùng. Bạn đóng ứng dụng đó rồi chạm Thử lại nhé.")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Thử lại" })).toHaveFocus();
    expect(screen.queryByText(/Micro đang tắt|cài đặt quyền/)).toBeNull();
  });

  it("micro bận, giao diện EN", async () => {
    installMedia({ getUserMedia: busy });
    renderWithIntl(<MicCheck />, en);
    await user().click(screen.getByRole("button", { name: "Allow microphone" }));

    expect(await screen.findByRole("heading", { name: "We can't use your microphone" })).toBeInTheDocument();
    expect(screen.getByText("Another app may be using it. Close that app, then tap Try again.")).toBeInTheDocument();
  });

  it.each([
    ["NotFoundError", "Chưa tìm thấy micro"],
    ["SecurityError", "Chưa ghi được"],
  ])("%s: hiện '%s', không nói micro đang tắt", async (name, heading) => {
    installMedia({ getUserMedia: failWith(name) });
    renderWithIntl(<MicCheck />);
    await user().click(screen.getByRole("button", { name: "Cho phép micro" }));

    expect(await screen.findByRole("heading", { name: heading })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Thử lại" })).toBeInTheDocument();
    expect(screen.queryByText(/Micro đang tắt|cài đặt quyền/)).toBeNull();
  });

  it("Thử lại mà vẫn bị chặn thì báo rõ", async () => {
    installMedia({ getUserMedia: denied });
    renderWithIntl(<MicCheck />);
    await user().click(screen.getByRole("button", { name: "Cho phép micro" }));

    await user().click(await screen.findByRole("button", { name: "Thử lại" }));

    expect(await screen.findByRole("status")).toHaveTextContent("Micro vẫn đang tắt.");
  });

  it("sẵn sàng: hướng dẫn VI, câu tiếng Anh, nghĩa VI, rồi hướng dẫn chỗ trống, theo đúng thứ tự", async () => {
    installMedia({ getUserMedia: async () => fakeStream().stream });
    const { container } = renderWithIntl(<MicCheck />);
    await toReady();

    const text = container.textContent ?? "";
    const order = [
      "Chạm nút ghi rồi đọc câu này:",
      "Hello, my name is …",
      "Xin chào, tôi tên là …",
      "Đọc tên của bạn vào chỗ …",
      "Đây chỉ là thử micro, bạn nói tiếng Việt cũng được.",
    ].map((s) => text.indexOf(s));
    expect(order.every((i) => i >= 0)).toBe(true);
    expect([...order].sort((a, b) => a - b)).toEqual(order);
    expect(screen.getByText("Hello, my name is …")).toHaveAttribute("lang", "en");
  });

  it("câu tiếng Anh là nội dung học, không đổi khi giao diện là EN", async () => {
    installMedia({ getUserMedia: async () => fakeStream().stream });
    renderWithIntl(<MicCheck />, en);
    await user().click(screen.getByRole("button", { name: "Allow microphone" }));

    expect(await screen.findByText("Hello, my name is …")).toHaveAttribute("lang", "en");
  });

  it.each([
    ["vi", undefined],
    ["en", en],
  ])("giao diện %s: nghĩa tiếng Việt gắn lang=vi để trình đọc màn hình đọc đúng giọng (L2)", async (_locale, messages) => {
    installMedia({ getUserMedia: async () => fakeStream().stream });
    renderWithIntl(<MicCheck />, messages);
    await user().click(screen.getByRole("button", { name: messages ? "Allow microphone" : "Cho phép micro" }));

    expect(await screen.findByText("Xin chào, tôi tên là …")).toHaveAttribute("lang", "vi");
  });

  it("đang ghi: đồng hồ 0:06 / 0:15 và nút Dừng; tự dừng ở 15 giây rồi cho nghe lại", async () => {
    installMedia({ getUserMedia: async () => fakeStream().stream });
    const { container } = renderWithIntl(<MicCheck />);
    await toReady();

    await user().click(screen.getByRole("button", { name: "Bắt đầu ghi" }));
    act(() => vi.advanceTimersByTime(6_000));
    expect(screen.getByText(/0:06 \/ 0:15/)).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Dừng" })).toBeInTheDocument();

    act(() => vi.advanceTimersByTime(9_000));
    expect(await screen.findByText("Đã ghi đủ 15 giây. Bạn nghe lại giọng mình nhé.")).toBeInTheDocument();
    expect(container.querySelector("audio")).toHaveAttribute("src", "blob:mic-check-1");
    expect(screen.getByRole("button", { name: "Nghe lại" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Ghi lại" })).toBeInTheDocument();
    expect(screen.getByText("Bản ghi chỉ ở trên máy và sẽ tự xóa khi bạn rời trang này.")).toBeInTheDocument();
  });

  it("không chấm điểm hay nhận xét phát âm, không gửi gì lên mạng", async () => {
    const media = installMedia({ getUserMedia: async () => fakeStream().stream });
    const { container } = renderWithIntl(<MicCheck />);
    await toReady();
    await user().click(screen.getByRole("button", { name: "Bắt đầu ghi" }));
    await user().click(screen.getByRole("button", { name: "Dừng" }));

    expect(await screen.findByRole("button", { name: "Nghe lại" })).toBeInTheDocument();
    expect(container.textContent).not.toMatch(/điểm|phát âm|giọng (của bạn )?(chuẩn|tốt|kém)/i);
    expect(media.fetchSpy).not.toHaveBeenCalled();
  });

  it("L4: không bắt đầu ghi được thì báo nhẹ nhàng và có Thử lại", async () => {
    installMedia({ failOn: "start", getUserMedia: async () => fakeStream().stream });
    renderWithIntl(<MicCheck />);
    await toReady();

    await user().click(screen.getByRole("button", { name: "Bắt đầu ghi" }));

    expect(await screen.findByRole("heading", { name: "Chưa ghi được" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Thử lại" })).toBeInTheDocument();
  });

  it("M3: dùng bàn phím, focus luôn chuyển sang nút chính của bước mới", async () => {
    installMedia({ getUserMedia: async () => fakeStream().stream });
    renderWithIntl(<MicCheck />);
    const u = user();

    await u.tab();
    expect(screen.getByRole("button", { name: "Cho phép micro" })).toHaveFocus();
    await u.keyboard("{Enter}");
    expect(await screen.findByRole("button", { name: "Bắt đầu ghi" })).toHaveFocus();

    await u.keyboard("{Enter}");
    expect(await screen.findByRole("button", { name: "Dừng" })).toHaveFocus();

    await u.keyboard("{Enter}");
    expect(await screen.findByRole("button", { name: "Nghe lại" })).toHaveFocus();

    await u.click(screen.getByRole("button", { name: "Xóa" }));
    expect(await screen.findByRole("button", { name: "Bắt đầu ghi" })).toHaveFocus();
  });

  it("M3: bắt đầu ghi thì trình đọc màn hình được báo đang ghi", async () => {
    installMedia({ getUserMedia: async () => fakeStream().stream });
    renderWithIntl(<MicCheck />);
    await toReady();

    await user().click(screen.getByRole("button", { name: "Bắt đầu ghi" }));

    expect(await screen.findByRole("status")).toHaveTextContent("Đang ghi");
  });

  it("M3: bị từ chối thì focus vào Thử lại", async () => {
    installMedia({ getUserMedia: denied });
    renderWithIntl(<MicCheck />);

    await user().click(screen.getByRole("button", { name: "Cho phép micro" }));

    expect(await screen.findByRole("button", { name: "Thử lại" })).toHaveFocus();
  });
});
