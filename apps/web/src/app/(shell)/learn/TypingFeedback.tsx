import { useEffect, useRef, type ReactNode } from "react";
import { useTranslations } from "next-intl";
import type { typingAnswer } from "./typingAnswer";

/** Ô nhập biến mất sau khi trả lời, nên chuyển focus sang kết quả để bàn phím và trình đọc màn hình đi tiếp từ đây. */
function Result({ children }: { children: ReactNode }) {
  const ref = useRef<HTMLParagraphElement>(null);
  useEffect(() => ref.current?.focus(), []);
  return <p ref={ref} tabIndex={-1} className="text-xl font-bold outline-none">{children}</p>;
}

export function SkippedFeedback({ lemma }: { lemma: string }) {
  const t = useTranslations("review");
  return (
    <div className="grid gap-3 border-t border-border pt-5">
      <Result>{t("skipped")}</Result>
      <dl className="grid gap-1 whitespace-pre-wrap break-words">
        <dt className="text-sm text-muted-foreground">{t("expected")}</dt>
        <dd aria-label={t("expected")} lang="en" className="text-xl font-bold">{lemma}</dd>
      </dl>
    </div>
  );
}

export function TypingFeedback({ answer }: { answer: ReturnType<typeof typingAnswer> }) {
  const t = useTranslations("review");
  const { result, typed, expected, width } = answer;
  const label = (value: string) => value === " " ? t("space") : value;
  const correction = !typed.change ? "missing" : !expected.change ? "extra" : "replace";

  return (
    <div className="grid gap-3 border-t border-border pt-5">
      <Result>{t(result)}</Result>
      {result === "near" && <p className="font-semibold text-primary">{t("suggestHard")}</p>}
      <dl className="grid gap-1 whitespace-pre-wrap break-words">
        <dt className="text-sm text-muted-foreground">{t("typed")}</dt>
        <dd aria-label={t("typed")} lang="en" className="text-xl">
          {typed.prefix}{typed.change && <del className="font-bold decoration-2">{typed.change}</del>}{typed.suffix}
        </dd>
        <dt className="mt-2 text-sm text-muted-foreground">{t("expected")}</dt>
        <dd aria-label={t("expected")} lang="en" className="text-xl">
          {expected.prefix}{expected.change && <ins className="font-bold decoration-2 underline-offset-4">{expected.change}</ins>}{expected.suffix}
        </dd>
      </dl>
      {width > 0 && <p>{width > 1 ? t("compare") : t(correction, {
        removed: label(typed.change), added: label(expected.change),
      })}</p>}
    </div>
  );
}
