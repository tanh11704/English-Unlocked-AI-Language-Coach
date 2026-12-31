import { FlexSuggestions } from "../Interests";
import { pageMetadata } from "@/i18n/pageMetadata";

export const generateMetadata = () => pageMetadata("nav", "ai");

export default function Page() {
  return <FlexSuggestions />;
}
