"use client";

import { useQueryClient } from "@tanstack/react-query";
import { useTranslations } from "next-intl";
import { useState } from "react";
import { logoutSession } from "@/api/client";
import { notifyLogout, SESSION_CLEARED_HEADER } from "@/api/logout";
import { Button } from "@/components/ui/button";
import { leavingPage } from "@/lib/leavingPage";

export function LogoutButton() {
  const t = useTranslations("profile");
  const client = useQueryClient();
  const [state, setState] = useState<"idle" | "pending" | "failed">("idle");

  async function logout() {
    setState("pending");
    try {
      const response = await logoutSession();
      // Gateway cũng có thể trả 502 trước khi BFF nhận được yêu cầu.
      const localOnly = response.status === 502 && response.headers.get(SESSION_CLEARED_HEADER) === "1";
      if (response.status !== 204 && !localOnly) {
        setState("failed");
        return;
      }
      client.clear();
      notifyLogout();
      leavingPage.allowed = true;
      window.location.replace(localOnly ? "/login?logout=local" : "/login");
    } catch {
      setState("failed");
    }
  }

  return (
    <>
      <Button variant="outline" data-leaves-page onClick={logout} disabled={state === "pending"}>
        {t("logout")}
      </Button>
      {state === "failed" && <p role="alert">{t("logoutFailed")}</p>}
    </>
  );
}
