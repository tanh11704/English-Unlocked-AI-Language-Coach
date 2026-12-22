import { describe, expect, it } from "vitest";
import en from "../../messages/en.json";
import vi from "../../messages/vi.json";
import { micCheckSample } from "./micCheck";

describe("nội dung học của màn thử micro (L2)", () => {
  it("nghĩa tiếng Việt nằm trong src/content, gắn lang vi", () => {
    expect(micCheckSample).toMatchObject({ meaning: { text: "Xin chào, tôi tên là …", lang: "vi" } });
  });

  it.each([
    ["vi", vi],
    ["en", en],
  ])("messages/%s.json không chứa câu mẫu hay nghĩa của nó", (_locale, messages) => {
    const raw = JSON.stringify(messages);
    expect(raw).not.toContain("Hello, my name is");
    expect(raw).not.toContain("Xin chào, tôi tên là");
  });
});
