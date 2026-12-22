import { useTranslations } from "next-intl";

export type Section = "home" | "learn" | "ai" | "progress" | "profile";

export function ComingSoon({ section }: { section: Section }) {
  const t = useTranslations("comingSoon");
  return (
    <section className="rounded-xl border border-border bg-surface p-6">
      <h1 className="text-xl font-bold">{t("title")}</h1>
      <p className="mt-2 text-base text-muted-foreground">{t(section)}</p>
    </section>
  );
}
