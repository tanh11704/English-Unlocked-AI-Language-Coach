import { Mic } from "lucide-react";
import Link from "next/link";
import { useTranslations } from "next-intl";
import { Button } from "@/components/ui/button";

export type Section = "home" | "learn" | "ai" | "progress" | "profile";

export function ComingSoon({ section }: { section: Section }) {
  const t = useTranslations("comingSoon");
  const tNav = useTranslations("nav");
  return (
    <section className="flex flex-col gap-4 rounded-xl border border-border bg-surface p-6">
      <div>
        <h1 className="text-xl font-bold">{tNav(section)}</h1>
        <h2 className="mt-1 text-base font-semibold">{t("title")}</h2>
        <p className="mt-2 text-base text-muted-foreground">{t(section)}</p>
      </div>
      <div>
        <Button asChild variant="outline">
          <Link href="/mic-check">
            <Mic aria-hidden="true" />
            {t("micCheck")}
          </Link>
        </Button>
      </div>
    </section>
  );
}
