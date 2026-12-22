// @vitest-environment node
import { ESLint } from "eslint";
import { fileURLToPath } from "node:url";
import { describe, expect, it } from "vitest";

const cwd = fileURLToPath(new URL("../..", import.meta.url));

const eslint = new ESLint({ cwd });

async function lint(code: string, filePath = "src/app/x.tsx") {
  const [result] = await eslint.lintText(code, { filePath });
  return result.messages;
}

async function ruleIds(code: string, filePath: string) {
  return (await lint(code, filePath)).map((m) => m.ruleId);
}

const HARDCODED_ATTRIBUTE = /chuỗi hiển thị/;

describe("không hardcode chuỗi hiển thị", () => {
  it("báo lỗi khi component viết chữ thẳng trong JSX", async () => {
    const code = `export default function X() { return <p>Xin chào</p>; }\n`;
    expect(await ruleIds(code, "src/app/x.tsx")).toContain("react/jsx-no-literals");
  }, 30_000);

  it("cho phép chuỗi đi qua next-intl", async () => {
    const code = `export default function X({ t }: { t: (k: string) => string }) { return <p>{t("app.name")}</p>; }\n`;
    expect(await ruleIds(code, "src/app/x.tsx")).not.toContain("react/jsx-no-literals");
  }, 30_000);

  it.each(["aria-label", "placeholder", "alt", "title"])(
    "báo lỗi khi %s là chuỗi cứng, kể cả trong ngoặc nhọn",
    async (attr) => {
      for (const value of [`"Đóng"`, `{"Đóng"}`, "{`Đóng`}"]) {
        const code = `export default function X() { return <input ${attr}=${value} />; }\n`;
        const messages = await lint(code);
        expect(messages.map((m) => m.message).join("\n"), `${attr}=${value}`).toMatch(HARDCODED_ATTRIBUTE);
      }
    },
    30_000,
  );

  it("không báo nhầm className, href, type hay aria-label lấy từ t()", async () => {
    const code = [
      `export default function X({ t }: { t: (k: string) => string }) {`,
      `  return <a className="p-2" href="/learn" aria-label={t("nav.learn")}><input type="text" /></a>;`,
      `}`,
      ``,
    ].join("\n");
    expect(await lint(code)).toEqual([]);
  }, 30_000);

  it.each([
    ["điều kiện ba ngôi", `{open ? "Đóng" : "Mở"}`],
    ["template có biến", "{`Xin chào ${name}`}"],
    ["toán tử &&", `{open && "Đóng"}`],
    ["toán tử ||", `{label || "Đóng"}`],
    ["nối chuỗi", `{"Xin chào " + name}`],
  ])("báo lỗi khi aria-label có chuỗi cứng trong %s", async (_case, value) => {
    const code = `export default function X({ open, name, label }: { open: boolean; name: string; label?: string }) { return <button aria-label=${value} />; }\n`;
    const messages = await lint(code);
    expect(messages.map((m) => m.message).join("\n")).toMatch(HARDCODED_ATTRIBUTE);
  }, 30_000);

  it("không báo nhầm khi biểu thức chỉ chọn giữa các t() hoặc dùng số", async () => {
    const code = [
      `export default function X({ t, open, count }: { t: (k: string) => string; open: boolean; count: number }) {`,
      `  return <button aria-label={open ? t("close") : t("open")} title={count > 0 ? t("many") : t("none")} />;`,
      `}`,
      ``,
    ].join("\n");
    expect(await lint(code)).toEqual([]);
  }, 30_000);
});
