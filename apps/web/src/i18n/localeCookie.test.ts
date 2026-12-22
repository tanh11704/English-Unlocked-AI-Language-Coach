import { describe, expect, it } from "vitest";
import { type Locale, localeCookie } from "./locales";

describe("localeCookie (L1)", () => {
  it.each(["vi", "en"] as const)("%s: NEXT_LOCALE, Path=/, hạn 1 năm, SameSite=Lax", (locale) => {
    expect(localeCookie(locale)).toBe(`NEXT_LOCALE=${locale}; Path=/; Max-Age=31536000; SameSite=Lax`);
  });

  it("từ chối giá trị ngoài vi/en, không ghi cookie lạ", () => {
    expect(() => localeCookie("fr" as Locale)).toThrow();
    expect(() => localeCookie("en; Path=/x" as Locale)).toThrow();
  });
});
