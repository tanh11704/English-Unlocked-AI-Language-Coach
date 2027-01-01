import { useLocale, useTranslations } from "next-intl";
import type { LearnerProfilePersonalityId } from "@/api/generated/model";
import preview from "@/content/personalityPreview.json";

type Props = { style: LearnerProfilePersonalityId; level: number };

export function PersonalityPreview({ style, level }: Props) {
  const t = useTranslations("learner");
  const copy = useLocale() === "en" ? preview.en : preview.vi;
  const serious = style === "HR_RECRUITER" || style === "IELTS_EXAMINER";
  const joke = serious ? undefined : [undefined, copy.joke1, copy.joke2, copy.joke3][level];

  return (
    <section className="space-y-2 rounded-lg border border-border bg-surface p-4">
      <h2 className="font-semibold">{t("preview")}</h2>
      <p className="text-sm text-muted-foreground">{t("sampleLabel")}</p>
      <p lang="en">{preview.sample}</p>
      <p className="text-sm text-muted-foreground">{t("correctionLabel")}</p>
      <div role="status" aria-atomic="true" className="space-y-1">
        <p lang="en" className="font-semibold">{preview.correction}</p>
        <p>{copy[style]}{joke && <> {joke}</>}</p>
      </div>
    </section>
  );
}
