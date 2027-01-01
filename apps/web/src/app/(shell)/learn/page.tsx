import type { ReactNode } from "react";
import { Vocabulary } from "./Vocabulary";
import { pageMetadata } from "@/i18n/pageMetadata";

export const generateMetadata = () => pageMetadata("nav", "learn");

type Props = { searchParams: Promise<{ start?: string | string[] }> };

/** Trang chủ mở thẳng ôn tập hoặc form tạo bộ thẻ qua `?start=review` và `?start=deck`. */
export default function Page(): Promise<ReactNode>;
export default function Page(props: Props): Promise<ReactNode>;
export default async function Page(props?: Props) {
  const start = (await props?.searchParams)?.start;
  return <Vocabulary start={start === "review" || start === "deck" ? start : undefined} />;
}
