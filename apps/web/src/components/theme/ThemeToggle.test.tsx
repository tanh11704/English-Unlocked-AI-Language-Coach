import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it } from "vitest";
import { renderWithIntl } from "@/test/renderWithIntl";
import { ThemeToggle } from "./ThemeToggle";

function clearThemeCookie() {
  document.cookie = "eu_theme=; Path=/; Max-Age=0";
}

describe("ThemeToggle", () => {
  beforeEach(() => {
    document.documentElement.classList.remove("dark");
    clearThemeCookie();
  });

  it("bật chế độ tối: thêm class dark và lưu cookie để server render đúng lần sau", async () => {
    renderWithIntl(<ThemeToggle initialTheme="light" />);
    const toggle = screen.getByRole("button", { name: "Chế độ tối" });
    expect(toggle).toHaveAttribute("aria-pressed", "false");

    await userEvent.click(toggle);

    expect(toggle).toHaveAttribute("aria-pressed", "true");
    expect(document.documentElement).toHaveClass("dark");
    expect(document.cookie).toContain("eu_theme=dark");
  });

  it("tắt chế độ tối thì về sáng và lưu cookie light", async () => {
    document.documentElement.classList.add("dark");
    renderWithIntl(<ThemeToggle initialTheme="dark" />);

    await userEvent.click(screen.getByRole("button", { name: "Chế độ tối" }));

    expect(document.documentElement).not.toHaveClass("dark");
    expect(document.cookie).toContain("eu_theme=light");
  });

  it("điều khiển được bằng bàn phím", async () => {
    renderWithIntl(<ThemeToggle initialTheme="light" />);
    await userEvent.tab();
    expect(screen.getByRole("button", { name: "Chế độ tối" })).toHaveFocus();
    await userEvent.keyboard("{Enter}");
    expect(document.documentElement).toHaveClass("dark");
  });
});
