import { MicCheck } from "@/components/recorder/MicCheck";
import { pageMetadata } from "@/i18n/pageMetadata";

export const generateMetadata = () => pageMetadata("micCheck", "title");

export default function MicCheckPage() {
  return <MicCheck />;
}
