import { getLocale } from "next-intl/server";
import { ComingSoon } from "@/components/coming-soon/ComingSoon";
import { LocaleSwitcher } from "@/components/locale/LocaleSwitcher";
import { ThemeToggle } from "@/components/theme/ThemeToggle";
import { pageMetadata } from "@/i18n/pageMetadata";
import { resolveLocale } from "@/i18n/resolveLocale";
import { getTheme } from "@/theme/getTheme";

export const generateMetadata = () => pageMetadata("nav", "profile");

export default async function ProfilePage() {
  const [theme, locale] = await Promise.all([getTheme(), getLocale()]);
  return (
    <div className="flex flex-col gap-6">
      <ComingSoon section="profile" />
      <div className="flex flex-col items-start gap-6">
        <ThemeToggle initialTheme={theme} />
        <LocaleSwitcher initialLocale={resolveLocale(locale)} />
      </div>
    </div>
  );
}
