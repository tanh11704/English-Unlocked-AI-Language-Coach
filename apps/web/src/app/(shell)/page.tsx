import { ComingSoon } from "@/components/coming-soon/ComingSoon";
import { pageMetadata } from "@/i18n/pageMetadata";

export const generateMetadata = () => pageMetadata("nav", "home");

export default function HomePage() {
  return <ComingSoon section="home" />;
}
