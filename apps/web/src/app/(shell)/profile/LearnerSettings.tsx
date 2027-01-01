"use client";

import { useTranslations } from "next-intl";
import { useState, type FormEvent } from "react";
import { getLearnerProfile, putLearnerProfile } from "@/api/generated/endpoints/learner/learner";
import { LearnerProfilePersonalityId, type LearnerProfile } from "@/api/generated/model";
import { PersonalityPreview } from "./PersonalityPreview";
import { Button } from "@/components/ui/button";
import { useUnsavedChanges } from "@/components/unsaved/useUnsavedChanges";

type Profile = LearnerProfile;
const initial: Profile = {
  goals: [], dailyMinutes: 30, sourceLanguage: "vi", targetLanguage: "en", locale: "en-US",
};
const field = "mt-1 min-h-12 w-full rounded-lg border border-input-border bg-background px-3 focus-visible:ring-2 focus-visible:ring-ring";

export function LearnerSettings() {
  const t = useTranslations("learner");
  const [profile, setProfile] = useState<Profile>();
  const [state, setState] = useState<"idle" | "loading" | "loadError">("idle");

  async function load() {
    setState("loading");
    try {
      const data = await getLearnerProfile({ cache: "no-store" });
      setProfile(data ?? initial);
      setState("idle");
    } catch {
      setState("loadError");
    }
  }

  if (profile) return <Editor profile={profile} />;
  return (
    <div>
      {state === "loadError" && <p role="alert">{t("loadError")}</p>}
      <Button variant="outline" disabled={state === "loading"} onClick={load}>
        {t(state === "idle" ? "title" : state === "loading" ? "loading" : "retry")}
      </Button>
    </div>
  );
}

function Editor({ profile }: { profile: Profile }) {
  const t = useTranslations("learner");
  const [personalityId, setPersonality] = useState(profile.personalityId);
  const [roastLevel, setRoast] = useState(profile.roastLevel);
  const [minutes, setMinutes] = useState(String(profile.dailyMinutes));
  const [status, setStatus] = useState<"saving" | "saved" | "invalid" | "saveError" | null>(null);
  const saving = status === "saving";
  const unsaved = useUnsavedChanges();

  function edited() {
    setStatus(null);
    unsaved.setDirty(true);
  }

  async function save(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    const goals = form.getAll("goals").map(String);
    const dailyMinutes = Number(minutes);
    if (!goals.length || !Number.isInteger(dailyMinutes) || dailyMinutes < 5 || dailyMinutes > 240) {
      setStatus("invalid");
      return;
    }
    const body = {
      ...profile, goals, dailyMinutes, personalityId, roastLevel,
      locale: String(form.get("locale")),
      profession: String(form.get("profession")).trim() || undefined,
      techStack: String(form.get("stack")).split(",").map((v) => v.trim()).filter(Boolean),
    };
    setStatus("saving");
    try {
      const data = await putLearnerProfile(body);
      setStatus(data ? "saved" : "saveError");
      if (data) unsaved.setDirty(false);
    } catch {
      setStatus("saveError");
    }
  }

  return <>
    {unsaved.dialog}
    <form onSubmit={save} noValidate onChange={edited} className="border-y border-border py-5">
      <fieldset disabled={saving} className="flex min-w-0 flex-col gap-5">
        <legend className="mb-4 text-lg font-bold">{t("title")}</legend>
        <fieldset>
          <legend className="font-semibold">{t("goals")}</legend>
          {Array.from(new Set(["CONVERSATION", "INTERVIEW", ...profile.goals])).map((goal) => (
            <label key={goal} className="flex min-h-12 items-center gap-3">
              <input type="checkbox" className="size-5 accent-primary" name="goals" value={goal}
                defaultChecked={profile.goals.includes(goal)} />
              {goal === "CONVERSATION" ? t("conversation") : goal === "INTERVIEW" ? t("interview") : goal}
            </label>
          ))}
        </fieldset>
        <div>
          <label htmlFor="daily" className="font-semibold">{t("minutes")}</label>
          <div className="my-2 grid grid-cols-4 gap-2">
            {[20, 30, 60, 90].map((n) => (
              <Button type="button" key={n} aria-pressed={Number(minutes) === n}
                variant={Number(minutes) === n ? "default" : "outline"}
                onClick={() => { setMinutes(String(n)); edited(); }}>{n}</Button>
            ))}
          </div>
          <input id="daily" className={field} type="number" inputMode="numeric" min={5} max={240}
            value={minutes} onChange={(e) => setMinutes(e.target.value)} aria-describedby="daily-hint" />
          <p className="mt-2 text-sm text-muted-foreground" id="daily-hint">{t("hint")}</p>
        </div>
        <label>{t("personality")}
          <select className={field} value={personalityId ?? "FRIENDLY_MENTOR"}
            onChange={(event) => setPersonality(LearnerProfilePersonalityId[event.target.value as LearnerProfilePersonalityId])}>
            {Object.values(LearnerProfilePersonalityId).map((id) => (
              <option key={id} value={id}>{t(id)}</option>
            ))}
          </select>
        </label>
        <div>
          <label>{t("roast")}
            <select className={field} aria-describedby="roast-hint" value={roastLevel ?? 1}
              onChange={(event) => setRoast(Number(event.target.value))}>
              {([0, 1, 2, 3] as const).map((level) => (
                <option key={level} value={level}>{t(`level${level}`)}</option>
              ))}
            </select>
          </label>
          <p id="roast-hint" className="mt-2 text-sm text-muted-foreground">{t("roastHint")}</p>
        </div>
        <PersonalityPreview style={personalityId ?? "FRIENDLY_MENTOR"} level={roastLevel ?? 1} />
        <label>{t("profession")}<input name="profession" className={field} defaultValue={profile.profession} /></label>
        <label>{t("stack")}<input name="stack" className={field} placeholder={t("example")}
          defaultValue={profile.techStack?.join(", ")} /></label>
        <div>
          <p className="mb-2 font-semibold">{profile.sourceLanguage === "vi" && profile.targetLanguage === "en"
            ? t("languages") : [profile.sourceLanguage, profile.targetLanguage].join(" → ")}</p>
          <label>{t("accent")}
            <select name="locale" className={field} defaultValue={profile.locale}>
              {profile.targetLanguage === "en" && <>
                <option value="en-US">{t("us")}</option>
                <option value="en-GB">{t("uk")}</option>
              </>}
              {(!["en-US", "en-GB"].includes(profile.locale) || profile.targetLanguage !== "en") &&
                <option value={profile.locale}>{profile.locale}</option>}
            </select>
          </label>
        </div>
        <Button type="submit">{t(saving ? "saving" : "save")}</Button>
        {status && !saving && <p role={status === "saved" ? "status" : "alert"}>{t(status)}</p>}
      </fieldset>
    </form>
  </>;
}
