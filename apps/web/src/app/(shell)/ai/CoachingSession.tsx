"use client";

import { useTranslations } from "next-intl";
import { createContext, useState, type ReactNode } from "react";
import { Button } from "@/components/ui/button";

export const SeriousMode = createContext(false);

/** PER-03. Chưa gắn vào trang Luyện AI, chờ màn trò chuyện (EUALC-36). */
export function CoachingSession({ children }: { children: ReactNode }) {
  const t = useTranslations("coaching");
  const [seriousMode, setSeriousMode] = useState(false);

  return (
    <SeriousMode.Provider value={seriousMode}>
      <div className="flex flex-col gap-4">
        {seriousMode ? (
          <p role="status" className="py-3 font-medium">{t("seriousOn")}</p>
        ) : (
          <Button type="button" variant="outline" className="min-h-12 self-start"
            onClick={() => setSeriousMode(true)}>
            {t("serious")}
          </Button>
        )}
        {children}
      </div>
    </SeriousMode.Provider>
  );
}
