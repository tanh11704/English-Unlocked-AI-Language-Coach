import { defaultLocale, isLocale, type Locale } from "./locales";

export function resolveLocale(cookieValue: string | undefined): Locale {
  return cookieValue && isLocale(cookieValue) ? cookieValue : defaultLocale;
}
