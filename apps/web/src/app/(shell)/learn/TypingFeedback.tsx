import { useTranslations } from "next-intl";
import type { typingAnswer } from "./typingAnswer";

export function TypingFeedback({ answer }: { answer: ReturnType<typeof typingAnswer> }) {
  const t = useTranslations("review");
  const { result, typed, expected, width } = answer;
  const label = (value: string) => value === " " ? t("space") : value;
  const correction = !typed.change ? "missing" : !expected.change ? "extra" : "replace";

  return (
    <div className="grid gap-3 border-t border-border pt-5">
      <p className="text-xl font-bold">{t(result)}</p>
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
