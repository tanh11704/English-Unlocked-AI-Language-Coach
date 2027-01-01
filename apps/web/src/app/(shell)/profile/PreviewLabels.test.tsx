import { screen } from "@testing-library/react";
import { expect, it } from "vitest";
import { renderWithIntl } from "@/test/renderWithIntl";
import messages from "../../../../messages/vi.json";
import { PersonalityPreview } from "./PersonalityPreview";

it("nêu rõ câu nào cần sửa và câu nào đã sửa", () => {
  renderWithIntl(<PersonalityPreview style="FRIENDLY_MENTOR" level={0} />);
  expect.soft(screen.queryByText("Câu mẫu cần sửa")).toBeInTheDocument();
  expect.soft(screen.queryByText("Câu đã sửa")).toBeInTheDocument();
});

it("Giáo viên nghiêm khắc nêu một điểm đúng trước khi sửa", () => {
  renderWithIntl(<PersonalityPreview style="STRICT_TEACHER" level={0} />);
  expect(screen.getByRole("status")).toHaveTextContent(
    "“Yesterday” đúng. Động từ phải ở quá khứ. Dùng “went”, không dùng “go”. Đọc lại cả câu.",
  );
});

it("nhãn tiếng Anh có phần giải thích tiếng Việt", () => {
  expect.soft(messages.review.suggestHard).toBe("Gợi ý: Nhớ nhưng khó (Hard)");
  expect.soft(messages.learner.level2).toBe("2 · Cà khịa nhiều hơn (Roast)");
});
