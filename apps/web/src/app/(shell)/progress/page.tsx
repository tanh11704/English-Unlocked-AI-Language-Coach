import { ComingSoon } from "@/components/coming-soon/ComingSoon";
import { pageMetadata } from "@/i18n/pageMetadata";

export const generateMetadata = () => pageMetadata("nav", "progress");

export default function Page() {
  return <ComingSoon section="progress" />;
}
