import { getLocale } from "next-intl/server";
import { ProfileSummary } from "./ProfileSummary";
import { LogoutButton } from "@/components/auth/LogoutButton";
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
      <ProfileSummary />
      <div className="flex flex-col items-start gap-6">
        <ThemeToggle initialTheme={theme} />
        <LocaleSwitcher initialLocale={resolveLocale(locale)} />
        <LogoutButton />
      </div>
    </div>
  );
}
