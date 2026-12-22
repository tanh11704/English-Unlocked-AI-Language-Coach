import { screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { renderWithIntl } from "@/test/renderWithIntl";
import viMessages from "../../../messages/vi.json";
import { ComingSoon, type Section } from "./ComingSoon";

const sections: Section[] = ["home", "learn", "ai", "progress", "profile"];

describe("ComingSoon", () => {
  it.each(sections)("%s: có tiêu đề và một câu mô tả trung thực", (section) => {
    const { container } = renderWithIntl(<ComingSoon section={section} />);
    expect(screen.getByRole("heading", { name: "Phần này đang được chuẩn bị" })).toBeInTheDocument();
    const description = container.querySelector("p");
    expect(description?.textContent?.trim()).toBeTruthy();
  });

  it.each(sections)("%s: h1 là tên tab trong nav, câu 'đang chuẩn bị' xuống h2 (M7)", (section) => {
    renderWithIntl(<ComingSoon section={section} />);
    const h1s = screen.getAllByRole("heading", { level: 1 });
    expect(h1s).toHaveLength(1);
    expect(h1s[0].textContent).toBe(viMessages.nav[section]);
    expect(screen.getByRole("heading", { level: 2, name: viMessages.comingSoon.title })).toBeInTheDocument();
  });

  it("không hai tab nào trùng h1 (M7)", () => {
    const names = sections.map((section) => {
      const { unmount } = renderWithIntl(<ComingSoon section={section} />);
      const name = screen.getByRole("heading", { level: 1 }).textContent;
      unmount();
      return name;
    });
    expect(new Set(names).size).toBe(sections.length);
  });

  it("Tiến độ: nói rõ khi nào có dữ liệu thay vì hiện số 0", () => {
    renderWithIntl(<ComingSoon section="progress" />);
    expect(screen.getByText("Tiến độ của bạn sẽ xuất hiện sau buổi học đầu tiên.")).toBeInTheDocument();
  });

  it.each(sections)("%s: không có %, số liệu, streak, thanh tiến độ hay ổ khóa", (section) => {
    const { container } = renderWithIntl(<ComingSoon section={section} />);
    expect(container.textContent).toBeTruthy();
    expect(container.textContent).not.toMatch(/%|\d|streak|chuỗi ngày/i);
    expect(screen.queryByRole("progressbar")).toBeNull();
    expect(container.querySelector(".lucide-lock, .lucide-lock-keyhole")).toBeNull();
  });

  it.each(sections)("%s: có nút phụ Thử micro dẫn tới màn kiểm tra micro", (section) => {
    renderWithIntl(<ComingSoon section={section} />);
    expect(screen.getByRole("link", { name: "Thử micro" })).toHaveAttribute("href", "/mic-check");
  });
});
