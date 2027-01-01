"use client";

import { useEffect, useRef, useState, type FormEvent } from "react";
import { ArrowLeft, CheckCircle2, SlidersHorizontal } from "lucide-react";
import { useTranslations } from "next-intl";
import { ApiError } from "@/api/errors";
import { getReviewSettings, putReviewSettings } from "@/api/generated/endpoints/review-settings/review-settings";
import { listDueReviews, submitReview } from "@/api/generated/endpoints/review/review";
import type { DueReview, ReviewInput } from "@/api/generated/model";
import { Button } from "@/components/ui/button";
import { cn } from "@/lib/utils";
import { SkippedFeedback, TypingFeedback } from "./TypingFeedback";
import { typingAnswer } from "./typingAnswer";

type Review = DueReview;
type Input = ReviewInput;
const ratings = ["again", "hard", "good", "easy"] as const;
const retentionMin = 80;
const retentionMax = 97;
const retentionOptions = Array.from({ length: retentionMax - retentionMin + 1 }, (_, i) => retentionMin + i);
const selectField = "mt-1 min-h-12 w-full rounded-lg border border-input-border bg-background px-3 py-2 font-normal focus-visible:ring-2 focus-visible:ring-ring";

function ReviewSettingsPanel({ close, saved }: { close: () => void; saved: () => void }) {
  const t = useTranslations("review");
  const vocab = useTranslations("vocab");
  const [percent, setPercent] = useState<number>();
  const [revision, reload] = useState(0);
  const [error, setError] = useState<"load" | "save">();
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    const controller = new AbortController();
    getReviewSettings({ cache: "no-store", signal: controller.signal })
      .then((data) => {
        if (controller.signal.aborted) return;
        if (data) {
          setPercent(Math.min(retentionMax, Math.max(retentionMin, Math.round(data.desiredRetention * 100))));
        } else setError("load");
      })
      .catch(() => { if (!controller.signal.aborted) setError("load"); });
    return () => controller.abort();
  }, [revision]);

  function retryLoad() {
    setError(undefined);
    setPercent(undefined);
    reload((n) => n + 1);
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (percent === undefined || saving) return;
    setSaving(true);
    setError(undefined);
    try {
      await putReviewSettings({ desiredRetention: percent / 100 });
      saved();
    } catch {
      setError("save");
    } finally {
      setSaving(false);
    }
  }

  return (
    <section aria-labelledby="review-settings-title" className="rounded-2xl border border-border bg-surface p-6 shadow-sm">
      <h2 id="review-settings-title" className="mb-4 text-xl font-bold">{t("settings")}</h2>
      {percent === undefined && error === "load" && (
        <div role="alert" className="flex flex-wrap items-center gap-4">
          {t("settingsLoadError")}
          <Button variant="outline" onClick={retryLoad}>{vocab("retry")}</Button>
          <Button variant="outline" onClick={close}>{vocab("cancel")}</Button>
        </div>
      )}
      {percent === undefined && error !== "load" && (
        <div className="flex flex-wrap items-center justify-between gap-4">
          <p role="status">{vocab("loading")}</p>
          <Button variant="outline" onClick={close}>{vocab("cancel")}</Button>
        </div>
      )}
      {percent !== undefined && (
        <form onSubmit={submit} className="space-y-4">
          <fieldset disabled={saving} className="space-y-4">
            <label htmlFor="desired-retention" className="block font-medium">
              {t("retention")}
              <select id="desired-retention" className={selectField} value={percent}
                aria-describedby="retention-hint"
                onChange={(event) => {
                  setPercent(Number(event.target.value));
                  setError(undefined);
                }}>
                {retentionOptions.map((value) => (
                  <option key={value} value={value}>{t("retentionPercent", { value })}</option>
                ))}
              </select>
            </label>
            <p id="retention-hint" className="text-sm text-muted-foreground">{t("retentionHint")}</p>
            {error === "save" && <p role="alert">{t("settingsSaveError")}</p>}
            <div className="flex flex-wrap justify-end gap-2">
              <Button type="button" variant="outline" onClick={close}>{vocab("cancel")}</Button>
              <Button type="submit">{saving ? vocab("saving") : t("saveSettings")}</Button>
            </div>
          </fieldset>
        </form>
      )}
    </section>
  );
}

export function ReviewScreen({ close }: { close: () => void }) {
  const t = useTranslations("review");
  const vocab = useTranslations("vocab");
  const [queue, setQueue] = useState<Review[]>();
  const [total, setTotal] = useState(0);
  const [reviewed, setReviewed] = useState(false);
  const [draft, setDraft] = useState("");
  const [answer, setAnswer] = useState<ReturnType<typeof typingAnswer>>();
  const [revealed, reveal] = useState(false);
  const [revision, reload] = useState(0);
  const [error, setError] = useState<"load" | "failed" | "changed">();
  const [saving, setSaving] = useState(false);
  const [settingsOpen, setSettingsOpen] = useState(false);
  const pending = useRef<Input | null>(null);
  const locked = useRef(false);
  const current = queue?.[0];
  const meaning = current?.card.cardType === "MEANING" ? current.card.meaningVi?.trim() : undefined;
  const skipped = !!meaning && revealed && !answer;

  function checkAnswer(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!current || !draft.trim()) return;
    setAnswer(typingAnswer(draft, current.card.lemma));
    reveal(true);
  }

  function resetAnswer() {
    setAnswer(undefined);
    setDraft("");
    reveal(false);
  }

  useEffect(() => {
    const controller = new AbortController();
    listDueReviews({ cache: "no-store", signal: controller.signal })
      .then((data) => {
        if (controller.signal.aborted) return;
        if (data) {
          setQueue(data);
          setTotal(data.length);
        } else setError("load");
      })
      .catch(() => { if (!controller.signal.aborted) setError("load"); });
    return () => controller.abort();
  }, [revision]);

  function refresh() {
    setError(undefined);
    setQueue(undefined);
    reload((n) => n + 1);
  }

  function settingsSaved() {
    setSettingsOpen(false);
    resetAnswer();
    pending.current = null;
    refresh();
  }

  async function save(input: Input) {
    if (locked.current) return;
    locked.current = true;
    pending.current = input;
    setError(undefined);
    setSaving(true);
    try {
      await submitReview(input);
      pending.current = null;
      setReviewed(true);
      resetAnswer();
      if (queue && queue.length > 1) setQueue(queue.slice(1));
      else refresh();
    } catch (caught) {
      if (caught instanceof ApiError && (caught.status === 404 || caught.status === 409)) {
        pending.current = null;
        resetAnswer();
        setQueue(undefined);
        setError("changed");
      } else setError("failed");
    } finally {
      locked.current = false;
      setSaving(false);
    }
  }

  const controls = useRef<HTMLDivElement>(null);
  useEffect(() => {
    if (!current || saving || error || settingsOpen) return;
    function keydown(event: KeyboardEvent) {
      if (event.target instanceof HTMLInputElement) return;
      if (event.repeat || event.altKey || event.metaKey || event.ctrlKey || event.shiftKey) return;
      const index = revealed ? ["1", "2", "3", "4"].indexOf(event.key) : event.code === "Space" ? 0 : -1;
      const button = controls.current?.querySelectorAll("button")[index];
      if (!button || (event.code === "Space" && event.target instanceof HTMLButtonElement)) return;
      event.preventDefault();
      button.click();
    }
    window.addEventListener("keydown", keydown);
    return () => window.removeEventListener("keydown", keydown);
  }, [current, revealed, saving, error, settingsOpen]);

  function interval(seconds: number) {
    const unit = (n: number, key: "day" | "minute" | "second") =>
      `${n} ${t(n === 1 ? key : `${key}s`)}`;
    if (seconds >= 86400) return unit(seconds / 86400, "day");
    if (seconds < 60) return unit(seconds, "second");
    const minutes = unit(Math.floor(seconds / 60), "minute");
    return seconds % 60 ? `${minutes} ${unit(seconds % 60, "second")}` : minutes;
  }

  return (
    <section className="mx-auto max-w-3xl space-y-6">
      <header className="flex items-center justify-between gap-3">
        <Button variant="outline" onClick={close} disabled={saving}>
          <ArrowLeft aria-hidden="true" /><span className="sr-only sm:not-sr-only">{vocab("backList")}</span>
        </Button>
        <div className="text-center">
          <h1 className="text-2xl font-bold">{t("title")}</h1>
          {current && !settingsOpen && (
            <p className="text-sm tabular-nums text-muted-foreground">
              {t("progress", { current: total - queue.length + 1, total })}
            </p>
          )}
        </div>
        <Button variant="outline" onClick={() => setSettingsOpen(true)} disabled={saving || settingsOpen}>
          <SlidersHorizontal aria-hidden="true" /><span className="sr-only sm:not-sr-only">{t("settings")}</span>
        </Button>
      </header>
      {settingsOpen ? (
        <ReviewSettingsPanel close={() => setSettingsOpen(false)} saved={settingsSaved} />
      ) : <>
        {!queue && !error && <p role="status">{vocab("loading")}</p>}
        {queue?.length === 0 && <div role="status" className="grid justify-items-center gap-4 rounded-2xl bg-surface p-10">
          <CheckCircle2 className="size-10 text-primary" aria-hidden="true" />
          <h2 className="text-xl font-semibold">{t(reviewed ? "done" : "nothingDue")}</h2>
          {reviewed && <p>{t("doneNext")}</p>}
        </div>}
        {current && <>
          <article aria-live="polite" className="grid min-h-64 content-center gap-6 rounded-2xl border border-border bg-surface p-6 text-center shadow-sm">
            <p className="text-sm font-semibold text-primary">{revealed ? vocab(current.card.cardType) : t("hint")}</p>
            <h2 id="review-prompt" className="whitespace-pre-wrap break-words text-3xl font-bold">{meaning || current.card.front}</h2>
            {meaning && !revealed && (
              <form className="mx-auto grid w-full max-w-sm gap-4" onSubmit={checkAnswer}>
                <label className="grid gap-2 text-left font-medium">
                  {t("typing")}
                  <input key={current.card.id} autoFocus aria-describedby="review-prompt" className={selectField} value={draft} onChange={(event) => setDraft(event.target.value)}
                    autoComplete="off" autoCapitalize="none" autoCorrect="off" spellCheck={false} lang="en" />
                </label>
                <Button type="submit" disabled={!draft.trim()}>{t("check")}</Button>
                <Button type="button" variant="outline" onClick={() => reveal(true)}>{t("skip")}</Button>
              </form>
            )}
            {answer && <TypingFeedback answer={answer} />}
            {skipped && <SkippedFeedback lemma={current.card.lemma} />}
            {revealed && !meaning && <p className="whitespace-pre-wrap break-words border-t border-border pt-6 text-xl">{current.card.back}</p>}
          </article>
          <div ref={controls} className="grid grid-cols-2 gap-3 sm:grid-cols-4">
            {!revealed && !meaning && (
              <Button className="col-span-full" onClick={() => reveal(true)}>{t("show")}</Button>
            )}
            {revealed && ratings.slice(0, skipped ? 1 : undefined).map((key, index) => {
              const rating = key.toUpperCase() as Input["rating"];
              return <Button key={key} variant="outline" className={cn("min-w-0 flex-col gap-1 px-2 py-3", skipped && "col-span-full")}
                disabled={saving || !!error} aria-keyshortcuts={String(index + 1)}
                onClick={() => save({ cardId: current.card.id, rating, clientReviewId: crypto.randomUUID() })}>
                <span className="text-lg">{t(rating)}</span>
                <span className="text-sm font-normal text-muted-foreground">{t(`${rating}Hint`)}</span>
                <span className="text-sm tabular-nums text-primary">{interval(current.intervals[key])}</span>
              </Button>;
            })}
          </div>
        </>}
        {saving && <p role="status">{vocab("saving")}</p>}
        {error && <div role="alert" className="flex flex-wrap items-center gap-4">
          {error === "load" ? vocab("loadError") : t(error)}
          <Button onClick={() => pending.current ? save(pending.current) : refresh()}>{vocab("retry")}</Button>
        </div>}
      </>}
    </section>
  );
}
