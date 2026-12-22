import type { Metadata } from "next";
import { getTranslations } from "next-intl/server";

/** Title tab trình duyệt: "<tên trang> · <tên app>", theo locale hiện tại. */
export async function pageMetadata(namespace: string, key: string): Promise<Metadata> {
  const [t, app] = await Promise.all([getTranslations(namespace), getTranslations("app")]);
  return { title: `${t(key)} · ${app("name")}` };
}
