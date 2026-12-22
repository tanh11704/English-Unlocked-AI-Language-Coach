"use client";

import { useRouter } from "next/navigation";
import { useTranslations } from "next-intl";
import { useId, useState } from "react";
import { type Locale, localeCookie, locales } from "@/i18n/locales";

/** Nhóm radio gốc: Tab vào lựa chọn đang chọn, mũi tên để đổi. Server đọc cookie khi render lại. */
export function LocaleSwitcher({ initialLocale }: { initialLocale: Locale }) {
  const t = useTranslations("locale");
  const router = useRouter();
  const labelId = useId();
  const [locale, setLocale] = useState<Locale>(initialLocale);

  function choose(next: Locale) {
    if (next === locale) return;
    setLocale(next);
    document.cookie = localeCookie(next);
    router.refresh();
  }

  return (
    <div role="radiogroup" aria-labelledby={labelId} className="flex flex-col gap-2">
      <span id={labelId} className="text-base font-semibold">
        {t("label")}
      </span>
      <div className="flex flex-wrap gap-2">
        {locales.map((option) => (
          <label
            key={option}
            lang={option}
            className="flex min-h-12 cursor-pointer items-center gap-2 rounded-lg border border-input-border bg-surface px-4 has-[:focus-visible]:ring-2 has-[:focus-visible]:ring-ring"
          >
            <input
              type="radio"
              name="locale"
              value={option}
              checked={locale === option}
              onChange={() => choose(option)}
              className="size-4 accent-primary focus-visible:outline-none"
            />
            {t(option)}
          </label>
        ))}
      </div>
    </div>
  );
}
