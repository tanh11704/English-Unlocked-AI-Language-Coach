import { Vocabulary } from "./Vocabulary";
import { pageMetadata } from "@/i18n/pageMetadata";

export const generateMetadata = () => pageMetadata("nav", "learn");

export default function Page() {
  return <Vocabulary />;
}
