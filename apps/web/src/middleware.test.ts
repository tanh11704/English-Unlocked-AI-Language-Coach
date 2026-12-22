// @vitest-environment node
import { NextRequest } from "next/server";
import { describe, expect, it } from "vitest";
import { middleware } from "./middleware";

const APP = "http://localhost:3000";

function run(path: string, cookie?: string) {
  return middleware(new NextRequest(`${APP}${path}`, { headers: cookie ? { cookie } : {} }));
}

describe("middleware bảo vệ shell", () => {
  it("chưa đăng nhập thì chuyển về /login và nhớ trang đang mở", () => {
    const response = run("/learn");
    expect(response.status).toBe(307);
    expect(response.headers.get("location")).toBe(`${APP}/login?next=%2Flearn`);
  });

  it("đã có cookie phiên thì cho qua", () => {
    const response = run("/learn", "eu_access=tok");
    expect(response.headers.get("location")).toBeNull();
  });

  it("trang /login luôn mở được", () => {
    expect(run("/login").headers.get("location")).toBeNull();
  });
});
