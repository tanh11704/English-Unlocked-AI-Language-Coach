export const themes = ["light", "dark"] as const;
export type Theme = (typeof themes)[number];
export const THEME_COOKIE = "eu_theme";
export const defaultTheme: Theme = "light";
const ONE_YEAR_SECONDS = 60 * 60 * 24 * 365;

function isTheme(value: string): value is Theme {
  return (themes as readonly string[]).includes(value);
}

export function resolveTheme(cookieValue: string | undefined): Theme {
  return cookieValue && isTheme(cookieValue) ? cookieValue : defaultTheme;
}

export function themeCookie(theme: Theme): string {
  return `${THEME_COOKIE}=${theme}; Path=/; Max-Age=${ONE_YEAR_SECONDS}; SameSite=Lax`;
}
