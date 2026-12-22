import { screen, within } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { renderWithIntl } from "@/test/renderWithIntl";
import { AppNav } from "./AppNav";

const nav = { pathname: "/" };
vi.mock("next/navigation", () => ({ usePathname: () => nav.pathname }));

const tabs = [
  ["Trang chủ", "/"],
  ["Học", "/learn"],
  ["Luyện AI", "/ai"],
  ["Tiến độ", "/progress"],
  ["Cá nhân", "/profile"],
] as const;

describe("AppNav", () => {
  beforeEach(() => {
    nav.pathname = "/";
  });

  it("có đủ 5 tab với nhãn chữ, icon trang trí và đúng đường dẫn", () => {
    renderWithIntl(<AppNav />);
    const region = screen.getByRole("navigation", { name: "Điều hướng chính" });
    const links = within(region).getAllByRole("link");

    expect(links.map((l) => [l.textContent, l.getAttribute("href")])).toEqual(tabs);
    for (const link of links) {
      expect(link.querySelector("svg")).toHaveAttribute("aria-hidden", "true");
    }
  });

  it("đánh dấu tab đang mở bằng aria-current, không chỉ bằng màu", () => {
    nav.pathname = "/learn";
    renderWithIntl(<AppNav />);
    expect(screen.getByRole("link", { name: "Học" })).toHaveAttribute("aria-current", "page");
    for (const [name] of tabs.filter(([n]) => n !== "Học")) {
      expect(screen.getByRole("link", { name })).not.toHaveAttribute("aria-current");
    }
  });

  it("trang con vẫn giữ tab cha, Trang chủ chỉ active ở /", () => {
    nav.pathname = "/learn/vocabulary";
    renderWithIntl(<AppNav />);
    expect(screen.getByRole("link", { name: "Học" })).toHaveAttribute("aria-current", "page");
    expect(screen.getByRole("link", { name: "Trang chủ" })).not.toHaveAttribute("aria-current");
  });
});
