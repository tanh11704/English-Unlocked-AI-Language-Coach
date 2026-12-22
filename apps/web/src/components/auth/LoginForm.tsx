"use client";

import { useRouter, useSearchParams } from "next/navigation";
import { useTranslations } from "next-intl";
import { type FormEvent, useState } from "react";
import { bffUrl } from "@/api/client";
import { isUnavailableStatus } from "@/api/errors";
import { Button } from "@/components/ui/button";

type ErrorKey = "invalidCredentials" | "network" | "generic";

/**
 * Chỉ cho quay về đường dẫn cùng origin, chống open redirect.
 * Phân tích bằng URL như trình duyệt (bỏ tab/LF/CR, hiểu "/\\" là "//") rồi so origin.
 */
function safeNext(next: string | null): string {
  if (!next?.startsWith("/")) return "/";
  try {
    const url = new URL(next, window.location.origin);
    return url.origin === window.location.origin ? `${url.pathname}${url.search}${url.hash}` : "/";
  } catch {
    return "/";
  }
}

const CREDENTIAL_ERRORS = new Set(["IDENTITY_INVALID_CREDENTIALS", "IDENTITY_PASSWORD_INVALID", "INVALID_REQUEST"]);

/** Chỉ 400/401 mới là lỗi do thông tin đăng nhập; 403/404 của BFF là lỗi hệ thống, không đổ cho người học. */
function isCredentialError(status: number, errorCode?: string): boolean {
  return (status === 400 || status === 401) && !!errorCode && CREDENTIAL_ERRORS.has(errorCode);
}

export function LoginForm() {
  const t = useTranslations("login");
  const te = useTranslations("errors");
  const router = useRouter();
  const searchParams = useSearchParams();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState<ErrorKey | null>(null);
  const [submitting, setSubmitting] = useState(false);

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSubmitting(true);
    setError(null);
    try {
      const response = await fetch(bffUrl("/auth/login"), {
        method: "POST",
        headers: { "content-type": "application/json" },
        body: JSON.stringify({ email, password }),
      });
      if (response.ok) {
        router.replace(safeNext(searchParams.get("next")));
        return;
      }
      if (isUnavailableStatus(response.status)) {
        setError("network");
        return;
      }
      const problem = (await response.json().catch(() => ({}))) as { errorCode?: string };
      setError(isCredentialError(response.status, problem.errorCode) ? "invalidCredentials" : "generic");
    } catch {
      setError("network");
    } finally {
      setSubmitting(false);
    }
  }

  const message = error === "invalidCredentials" ? t("invalidCredentials") : error ? te(error) : null;

  return (
    <form onSubmit={onSubmit} aria-busy={submitting} className="flex flex-col gap-4" noValidate>
      <h1 className="text-2xl font-bold">{t("title")}</h1>
      <label className="flex flex-col gap-1 font-semibold">
        {t("email")}
        <input
          type="email"
          name="email"
          autoComplete="email"
          required
          value={email}
          onChange={(e) => setEmail(e.target.value)}
          className="min-h-12 rounded-lg border border-input-border bg-surface px-3 font-normal focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring"
        />
      </label>
      <label className="flex flex-col gap-1 font-semibold">
        {t("password")}
        <input
          type="password"
          name="password"
          autoComplete="current-password"
          required
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          className="min-h-12 rounded-lg border border-input-border bg-surface px-3 font-normal focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring"
        />
      </label>
      {message && (
        <p role="alert" className="rounded-lg border border-border bg-surface p-3">
          {message}
        </p>
      )}
      <Button type="submit" disabled={submitting}>
        {t("submit")}
      </Button>
    </form>
  );
}
