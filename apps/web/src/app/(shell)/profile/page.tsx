import { ComingSoon } from "@/components/coming-soon/ComingSoon";
import { ThemeToggle } from "@/components/theme/ThemeToggle";
import { getTheme } from "@/theme/getTheme";

export default async function ProfilePage() {
  const theme = await getTheme();
  return (
    <div className="flex flex-col gap-6">
      <ComingSoon section="profile" />
      <div>
        <ThemeToggle initialTheme={theme} />
      </div>
    </div>
  );
}
