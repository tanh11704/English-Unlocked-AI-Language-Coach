"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { useTranslations } from "next-intl";
import { listDecks } from "@/api/generated/endpoints/deck/deck";
import { listDueReviews } from "@/api/generated/endpoints/review/review";
import { Button } from "@/components/ui/button";

type Start = "review" | "create" | "add" | "failed";

/** Bước học kế tiếp. Lỗi tải thì mời thử lại, không suy ra là chưa có bộ thẻ. */
export function HomeStart() {
  const t = useTranslations("home");
  const review = useTranslations("review");
  const vocab = useTranslations("vocab");
  const [start, setStart] = useState<Start>();
  const [revision, reload] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    const options = { cache: "no-store", signal: controller.signal } as const;
    Promise.all([listDueReviews(options), listDecks(options)])
      .then(([due, decks]) => {
        if (controller.signal.aborted) return;
        if (!due || !decks) setStart("failed");
        else setStart(due.length ? "review" : decks.length ? "add" : "create");
      })
      .catch(() => { if (!controller.signal.aborted) setStart("failed"); });
    return () => controller.abort();
  }, [revision]);

  function retry() {
    setStart(undefined);
    reload((n) => n + 1);
  }

  return (
    <div className="grid gap-4 rounded-xl border border-border bg-surface p-6">
      {!start && <p role="status">{vocab("loading")}</p>}
      {start === "failed" && (
        <div role="alert" className="grid gap-4">
          {vocab("loadError")}
          <Button onClick={retry}>{vocab("retry")}</Button>
        </div>
      )}
      {start === "review" && <Button asChild><Link href="/learn?start=review">{review("title")}</Link></Button>}
      {start === "create" && <Button asChild><Link href="/learn?start=deck">{t("create")}</Link></Button>}
      {start === "add" && <>
        <p>{t("nothingDue")}</p>
        <Button asChild><Link href="/learn">{vocab("add")}</Link></Button>
      </>}
    </div>
  );
}
