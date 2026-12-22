import { defaultLocale, type Locale, locales } from "./locales";

function isLocale(value: string): value is Locale {
  return (locales as readonly string[]).includes(value);
}

export function resolveLocale(cookieValue: string | undefined): Locale {
  return cookieValue && isLocale(cookieValue) ? cookieValue : defaultLocale;
}
