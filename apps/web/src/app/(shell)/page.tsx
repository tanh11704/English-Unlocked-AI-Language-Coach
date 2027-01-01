import { ComingSoon } from "@/components/coming-soon/ComingSoon";
import { pageMetadata } from "@/i18n/pageMetadata";
import { HomeStart } from "./HomeStart";

export const generateMetadata = () => pageMetadata("nav", "home");

export default function HomePage() {
  return (
    <div className="space-y-6">
      <HomeStart />
      <ComingSoon section="home" />
    </div>
  );
}
