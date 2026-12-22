import { Mic } from "lucide-react";
import Link from "next/link";
import { useTranslations } from "next-intl";
import { Button } from "@/components/ui/button";

export type Section = "home" | "learn" | "ai" | "progress" | "profile";

export function ComingSoon({ section }: { section: Section }) {
  const t = useTranslations("comingSoon");
  return (
    <section className="flex flex-col gap-4 rounded-xl border border-border bg-surface p-6">
      <div>
        <h1 className="text-xl font-bold">{t("title")}</h1>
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
