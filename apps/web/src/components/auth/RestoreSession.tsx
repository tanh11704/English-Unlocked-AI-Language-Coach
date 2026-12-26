"use client";

import { useTranslations } from "next-intl";
import { useEffect } from "react";
import { refreshSession } from "@/api/client";
import { safeNext } from "@/components/auth/safeNext";

export function RestoreSession({ target }: { target: string }) {
  const t = useTranslations("login");
  useEffect(() => {
    let active = true;
    const next = safeNext(target);
    void refreshSession().then((ok) => {
      if (active) window.location.replace(ok ? next : "/login?" + new URLSearchParams({ next }));
    });
    return () => { active = false; };
  }, [target]);

  return <main role="status" className="p-6">{t("restoring")}</main>;
}
