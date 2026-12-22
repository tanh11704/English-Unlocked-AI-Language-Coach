import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { renderWithIntl } from "@/test/renderWithIntl";
import { LocaleSwitcher } from "./LocaleSwitcher";

const refresh = vi.fn();
vi.mock("next/navigation", () => ({ useRouter: () => ({ refresh }) }));

function clearLocaleCookie() {
  document.cookie = "NEXT_LOCALE=; Path=/; Max-Age=0";
}

describe("LocaleSwitcher (L1)", () => {
  beforeEach(() => {
    refresh.mockClear();
    clearLocaleCookie();
  });

  it("là nhóm có nhãn, hai lựa chọn có lang đúng, đánh dấu ngôn ngữ hiện tại", () => {
    renderWithIntl(<LocaleSwitcher initialLocale="vi" />);
    const group = screen.getByRole("radiogroup", { name: "Ngôn ngữ giao diện" });
    expect(group).toBeInTheDocument();

    const vi_ = screen.getByRole("radio", { name: "Tiếng Việt" });
    const en = screen.getByRole("radio", { name: "English" });
    expect(vi_).toBeChecked();
    expect(en).not.toBeChecked();
    expect(vi_.closest("[lang]")).toHaveAttribute("lang", "vi");
    expect(en.closest("[lang]")).toHaveAttribute("lang", "en");
  });

  it("chọn English: lưu cookie NEXT_LOCALE=en rồi render lại từ server", async () => {
    renderWithIntl(<LocaleSwitcher initialLocale="vi" />);

    await userEvent.click(screen.getByRole("radio", { name: "English" }));

    expect(document.cookie).toContain("NEXT_LOCALE=en");
    expect(refresh).toHaveBeenCalledTimes(1);
  });

  it("chọn lại ngôn ngữ đang dùng thì không làm gì", async () => {
    renderWithIntl(<LocaleSwitcher initialLocale="vi" />);

    await userEvent.click(screen.getByRole("radio", { name: "Tiếng Việt" }));

    expect(document.cookie).not.toContain("NEXT_LOCALE");
    expect(refresh).not.toHaveBeenCalled();
  });

  it("dùng được bằng bàn phím: Tab vào lựa chọn đang chọn, mũi tên sang English", async () => {
    renderWithIntl(<LocaleSwitcher initialLocale="vi" />);

    await userEvent.tab();
    expect(screen.getByRole("radio", { name: "Tiếng Việt" })).toHaveFocus();
    await userEvent.keyboard("{ArrowDown}");

    expect(screen.getByRole("radio", { name: "English" })).toBeChecked();
    expect(document.cookie).toContain("NEXT_LOCALE=en");
    expect(refresh).toHaveBeenCalledTimes(1);
  });
});
