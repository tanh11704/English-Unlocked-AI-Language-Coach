"use client";

import { Moon } from "lucide-react";
import { useTranslations } from "next-intl";
import { useState } from "react";
import { Button } from "@/components/ui/button";
import { type Theme, themeCookie } from "@/theme/theme";

export function ThemeToggle({ initialTheme }: { initialTheme: Theme }) {
  const t = useTranslations("theme");
  const [theme, setTheme] = useState<Theme>(initialTheme);
  const isDark = theme === "dark";

  function toggle() {
    const next: Theme = isDark ? "light" : "dark";
    setTheme(next);
    document.documentElement.classList.toggle("dark", next === "dark");
    document.cookie = themeCookie(next);
  }

  return (
    <Button type="button" variant="outline" aria-pressed={isDark} onClick={toggle}>
      <Moon aria-hidden="true" />
      {t("dark")}
    </Button>
  );
}
