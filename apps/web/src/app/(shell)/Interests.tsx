"use client";

import { useQuery } from "@tanstack/react-query";
import Link from "next/link";
import { useTranslations } from "next-intl";
import { useState, type FormEvent } from "react";
import { getLearnerInterests, putLearnerInterests } from "@/api/generated/endpoints/learner/learner";
import type { LearnerInterests } from "@/api/generated/model";
import { Button } from "@/components/ui/button";
import { useUnsavedChanges } from "@/components/unsaved/useUnsavedChanges";

const tags = ["tech", "travel", "football", "food", "music"] as const;

function useInterests(enabled = true) {
  return useQuery({
    queryKey: ["me", "interests"],
    queryFn: async ({ signal }) => (await getLearnerInterests({ cache: "no-store", signal })) ?? { tags: [] },
    enabled, gcTime: 0, retry: false, refetchOnWindowFocus: false,
  });
}

function LoadState({ retry, failed }: { retry: () => void; failed: boolean }) {
  const t = useTranslations("interests");
  const learner = useTranslations("learner");
  if (!failed) return <p role="status">{t("loading")}</p>;
  return (
    <div>
      <p role="alert">{t("loadError")}</p>
      <Button variant="outline" onClick={retry}>{learner("retry")}</Button>
    </div>
  );
}

export function InterestSettings({ initiallyOpen = false }: { initiallyOpen?: boolean }) {
  const t = useTranslations("interests");
  const [open, setOpen] = useState(initiallyOpen);
  const query = useInterests(open);
  if (!open) return (
    <Button className="self-start" variant="outline" onClick={() => setOpen(true)}>{t("title")}</Button>
  );
  if (!query.data) return <LoadState retry={() => void query.refetch()} failed={query.isError} />;
  return <Editor initial={query.data} />;
}

function Editor({ initial }: { initial: LearnerInterests }) {
  const t = useTranslations("interests");
  const learner = useTranslations("learner");
  const [status, setStatus] = useState<"saving" | "saved" | "invalid" | "saveError" | null>(null);
  const unsaved = useUnsavedChanges();

  async function save(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    const selected = form.getAll("tags").map(String);
    const customText = String(form.get("customText")).trim();
    if (selected.length < 3 && !customText) {
      setStatus("invalid");
      return;
    }
    setStatus("saving");
    try {
      await putLearnerInterests({ tags: selected, customText: customText || undefined });
      setStatus("saved");
      unsaved.setDirty(false);
    } catch {
      setStatus("saveError");
    }
  }

  return <>
    {unsaved.dialog}
    <form onSubmit={save} onChange={() => { setStatus(null); unsaved.setDirty(true); }}>
      <fieldset disabled={status === "saving"} className="flex min-w-0 flex-col gap-3">
        <legend className="mb-2 font-semibold">{t("title")}</legend>
        <p role={status === "invalid" ? "alert" : undefined}>{t("hint")}</p>
        <div className="flex flex-wrap gap-2">
          {tags.map(tag => (
            <label key={tag} className="flex min-h-12 items-center gap-2 rounded-full border border-border px-3 has-checked:border-primary has-checked:bg-primary/10 focus-within:ring-2 focus-within:ring-ring">
              <input type="checkbox" name="tags" value={tag} autoFocus={tag === tags[0]} defaultChecked={initial.tags.includes(tag)} />
              {t(tag)}
            </label>
          ))}
        </div>
        <label>{t("custom")}
          <input name="customText" defaultValue={initial.customText} className="mt-1 min-h-12 w-full rounded-lg border border-input-border bg-background px-3 focus-visible:ring-2 focus-visible:ring-ring" />
        </label>
        <Button type="submit">{status === "saving" ? learner("saving") : t("save")}</Button>
        {status === "saved" && <p role="status">{t("saved")}</p>}
        {status === "saveError" && <p role="alert">{learner("saveError")}</p>}
      </fieldset>
    </form>
  </>;
}

export function FlexSuggestions() {
  const t = useTranslations("interests");
  const query = useInterests();
  const topics: LearnerInterests | undefined = query.data;
  return (
    <section className="flex flex-col gap-4 rounded-xl border border-border bg-surface p-6">
      <h1 className="text-xl font-bold">{t("flex")}</h1>
      <p>{t("chatSoon")}</p>
      {!topics ? <LoadState retry={() => void query.refetch()} failed={query.isError} /> :
        !topics.tags.length && !topics.customText ? <p>{t("empty")}</p> : (
          <ul className="flex flex-wrap gap-2">
            {tags.filter(tag => topics.tags.includes(tag)).map(tag => (
              <li key={tag} className="rounded-full bg-primary/10 px-4 py-2">{t(tag)}</li>
            ))}
            {topics.customText && <li className="wrap-anywhere rounded-xl bg-primary/10 px-4 py-2">{topics.customText}</li>}
          </ul>
        )}
      <Button asChild className="self-start"><Link href="/profile?edit=interests">{t("choose")}</Link></Button>
    </section>
  );
}
