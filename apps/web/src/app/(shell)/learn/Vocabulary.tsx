"use client";

import { useEffect, useState, type FormEvent } from "react";
import { ArrowLeft, BookOpen, ChevronRight, Layers, Pencil, Plus, Trash2 } from "lucide-react";
import { useTranslations } from "next-intl";
import { Button } from "@/components/ui/button";
import { useUnsavedChanges } from "@/components/unsaved/useUnsavedChanges";
import { ReviewScreen } from "./ReviewScreen";
import { ApiError } from "@/api/errors";
import { createCard, deleteCard, listCards, updateCard } from "@/api/generated/endpoints/card/card";
import { createDeck, deleteDeck, listDecks, updateDeck } from "@/api/generated/endpoints/deck/deck";
import type { Card, CardInput, Deck } from "@/api/generated/model";

type CardType = Card["cardType"];
const cardTypes = ["MEANING", "CLOZE", "LISTENING", "SPEAKING"] as const;
type Entry = Deck | Card;
type Action = { mode: "edit"; entry?: Entry } | { mode: "delete"; entry: Entry };
const kinds = ["WORD", "PHRASE", "COLLOCATION", "PHRASAL_VERB", "IDIOM", "PATTERN", "PHONEME", "CONNECTED_SPEECH"] as const;
const notes = ["ipa", "meaningVi", "definitionEn", "example", "collocations", "commonMistake", "memoryHook"] as const;
const input = "mt-1 min-h-12 w-full rounded-lg border border-input-border bg-background px-3 py-2 font-normal focus-visible:ring-2 focus-visible:ring-ring";

async function write(deck: Deck | undefined, action: Action, form: FormData, types: CardType[]) {
  const id = action.entry?.id;
  const text = (key: string) => String(form.get(key) ?? "").trim();
  if (action.mode === "delete") {
    if (deck) await deleteCard(deck.id, action.entry.id);
    else await deleteDeck(action.entry.id);
    return true;
  }
  if (!deck) {
    const body = { name: text("name"), description: text("description") || undefined };
    if (!body.name) return false;
    if (id) await updateDeck(id, body);
    else await createDeck(body);
    return true;
  }
  const original = action.entry && "front" in action.entry ? action.entry.front : undefined;
  // Browsers normalize textarea line endings to LF, even if only the back was edited.
  const front = original?.replace(/\r\n?/g, "\n") === form.get("front") ? original : text("front");
  const body: CardInput = {
    cardTypes: id ? undefined : types,
    front, back: text("back"), lemma: text("lemma") || front,
    kind: text("kind") as Card["kind"], ipa: text("ipa") || undefined,
    meaningVi: text("meaningVi") || undefined, definitionEn: text("definitionEn") || undefined,
    example: text("example") || undefined, memoryHook: text("memoryHook") || undefined,
    commonMistake: text("commonMistake") || undefined,
    collocations: text("collocations").split("\n").map((line) => line.trim()).filter(Boolean),
  };
  if (!body.front.trim() || !body.back) return false;
  if (id) await updateCard(deck.id, id, body);
  else await createCard(deck.id, body);
  return true;
}

function Editor({ deck, action, close, saved, sharedCloze }: {
  sharedCloze: boolean;
  deck?: Deck; action: Action; close: () => void; saved: () => void;
}) {
  const t = useTranslations("vocab");
  const [busy, setBusy] = useState(false);
  const [types, setTypes] = useState<CardType[]>(["MEANING"]);
  const [error, setError] = useState<"chooseType" | "needsExample" | "invalid" | "duplicate" | "failed">();
  const unsaved = useUnsavedChanges();
  const item = action.entry;
  const card = item && "front" in item ? item : undefined;
  const collection = item && "name" in item ? item : undefined;
  const removing = action.mode === "delete";
  const needsExample = card ? sharedCloze : types.includes("CLOZE");
  const title = removing ? deck ? "deleteCard" : "deleteDeck"
    : deck ? card ? "editCard" : "add" : collection ? "editDeck" : "newDeck";

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (busy) return;
    const data = new FormData(event.currentTarget);
    if (deck && !removing) {
      if (!types.length) return setError("chooseType");
      if (needsExample && !String(data.get("example") ?? "").trim()) return setError("needsExample");
    }
    setBusy(true);
    setError(undefined);
    try {
      const ok = await write(deck, action, data, types);
      if (!ok) setError("invalid");
      else saved();
    } catch (caught) {
      setError(caught instanceof ApiError && caught.status === 409 ? "duplicate" : "failed");
    } finally {
      setBusy(false);
    }
  }

  return <>
    {unsaved.dialog}
    <form onSubmit={submit} onChange={() => unsaved.setDirty(true)} className="rounded-2xl border border-border bg-surface p-5 shadow-sm">
      <h1 className="mb-5 text-xl font-bold">{t(title)}</h1>
      <fieldset disabled={busy} className="grid min-w-0 gap-4 font-medium">
        {removing ? (
          <div className="break-words">
            {card && <p className="text-sm text-primary">{t(card.cardType)}</p>}
            <p className="whitespace-pre-wrap">{collection?.name ?? card?.front}</p>
          </div>
        ) : deck ? (
          <>
            <p className="text-sm font-normal text-muted-foreground">{t("hint")}</p>
            {!card && (
              <fieldset>
                <legend>{t("types")}</legend>
                <div className="mt-2 grid grid-cols-2 gap-2 sm:grid-cols-4">
                  {cardTypes.map((type) => (
                    <label key={type} className="flex min-h-12 cursor-pointer items-center gap-2 rounded-lg border border-border px-3 has-checked:border-primary has-checked:text-primary">
                      <input type="checkbox" className="size-4 accent-primary" checked={types.includes(type)}
                        onChange={({ target }) => {
                          setTypes(target.checked ? [...types, type] : types.filter((value) => value !== type));
                          setError(undefined);
                        }} />
                      {t(type)}
                    </label>
                  ))}
                </div>
              </fieldset>
            )}
            <label>{t("front")}<textarea autoFocus rows={2} className={input} name="front" required defaultValue={card?.front} /></label>
            <label>{t("back")}<textarea className={input} name="back" required defaultValue={card?.back} /></label>
            <details open={!!card || needsExample}>
              <summary className="cursor-pointer py-3 text-primary">{t("more")}</summary>
              <div className="grid gap-4 sm:grid-cols-2">
                <label>{t("lemma")}<input name="lemma" className={input} defaultValue={card?.lemma} /></label>
                <label>{t("kind")}<select name="kind" className={input} defaultValue={card?.kind ?? "WORD"}>
                  {kinds.map((kind) => <option key={kind} value={kind}>{t(kind)}</option>)}
                </select></label>
                {notes.map((key) => (
                  <label key={key} className={key === "memoryHook" ? "sm:col-span-2" : ""}>
                    {t(key)}
                    <textarea rows={2} name={key} className={input}
                      defaultValue={key === "collocations" ? card?.collocations?.join("\n") : card?.[key]} />
                  </label>
                ))}
              </div>
            </details>
          </>
        ) : (
          <>
            <label>{t("name")}<input autoFocus required name="name" className={input} defaultValue={collection?.name} /></label>
            <label>{t("description")}<textarea name="description" className={input} defaultValue={collection?.description} /></label>
          </>
        )}
        {error && <p role="alert">{t(error)}</p>}
        <div className="flex flex-wrap justify-end gap-2">
          <Button type="button" variant="outline" onClick={() => unsaved.confirm(close)}>{t("cancel")}</Button>
          <Button type="submit">{t(busy ? "saving" : removing ? "delete" : deck ? "save" : "saveDeck")}</Button>
        </div>
      </fieldset>
    </form>
  </>;
}

export function Vocabulary({ start }: { start?: "review" | "deck" }) {
  const review = useTranslations("review");
  const [reviewing, setReviewing] = useState(start === "review");
  const t = useTranslations("vocab");
  const [deck, setDeck] = useState<Deck>();
  const [action, setAction] = useState<Action | undefined>(start === "deck" ? { mode: "edit" } : undefined);
  const [entries, setEntries] = useState<Entry[]>();
  const [failed, setFailed] = useState(false);
  const [revision, setRevision] = useState(0);

  // `?start=` chỉ dùng một lần, để tải lại trang không mở lại form hoặc lượt ôn.
  useEffect(() => {
    if (start) window.history.replaceState(null, "", "/learn");
  }, [start]);

  useEffect(() => {
    let active = true;
    const load = deck
      ? listCards(deck.id, { cache: "no-store" })
      : listDecks({ cache: "no-store" });
    load.then((data) => {
      if (!active) return;
      if (data) setEntries(data);
      else setFailed(true);
    }).catch(() => { if (active) setFailed(true); });
    return () => { active = false; };
  }, [deck, revision]);

  function refresh(next?: Deck) {
    setDeck(next);
    setAction(undefined);
    setEntries(undefined);
    setFailed(false);
    setRevision((v) => v + 1);
  }

  if (reviewing) return <ReviewScreen close={() => setReviewing(false)} />;
  const editing = action?.entry;
  const sharedCloze = !!editing && "itemId" in editing && !!entries?.some((entry) =>
    "itemId" in entry && entry.itemId === editing.itemId && entry.cardType === "CLOZE");
  if (action) return <Editor sharedCloze={sharedCloze} deck={deck} action={action} close={() => setAction(undefined)} saved={() => refresh(deck)} />;
  const frontCounts = new Map<string, number>();
  for (const entry of entries ?? []) {
    if ("front" in entry) frontCounts.set(entry.front, (frontCounts.get(entry.front) ?? 0) + 1);
  }

  return (
    <section className="space-y-5">
      {deck && <Button variant="outline" onClick={() => refresh()}><ArrowLeft />{t("backList")}</Button>}
      <header className="flex flex-wrap items-center justify-between gap-4 rounded-2xl bg-primary p-6 text-primary-foreground">
        <div className="min-w-0 flex-1 basis-64">
          <Layers aria-hidden="true" className="mb-4 size-8" />
          <h1 className="break-words text-2xl font-bold">{deck?.name ?? t("title")}</h1>
          <p className="mt-2 break-words">{deck?.description || t(deck ? "hint" : "intro")}</p>
        </div>
        {!deck && <Button variant="outline" className="text-primary" onClick={() => setReviewing(true)}>
          <BookOpen aria-hidden="true" />{review("title")}
        </Button>}
        <Button variant="outline" className="text-primary" onClick={() => setAction({ mode: "edit" })}>
          <Plus aria-hidden="true" />{t(deck ? "add" : "newDeck")}
        </Button>
      </header>
      {failed ? <div role="alert" className="flex items-center gap-4">
        {t("loadError")}<Button variant="outline" onClick={() => refresh(deck)}>{t("retry")}</Button>
      </div> : !entries ? <p role="status">{t("loading")}</p> : entries.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-input-border p-8 text-center text-muted-foreground">
          <BookOpen aria-hidden="true" className="mx-auto mb-3 size-8" />
          {t(deck ? "emptyCards" : "empty")}
        </div>
      ) : (
        <ul className="grid gap-3">
          {entries.map((entry) => {
            const isDeck = "name" in entry;
            const name = isDeck ? entry.name : entry.front;
            const actionName = !isDeck && (frontCounts.get(name) ?? 0) > 1
              ? t("cardLabel", { type: t(entry.cardType), front: name })
              : name;
            return (
              <li key={entry.id} className="flex items-center gap-1 rounded-xl border border-border bg-surface p-2 shadow-sm">
                <button className="flex min-h-14 min-w-0 flex-1 items-center gap-3 rounded-lg p-2 text-left hover:bg-background focus-visible:ring-2 focus-visible:ring-ring"
                  onClick={() => isDeck ? refresh(entry) : setAction({ mode: "edit", entry })}>
                  <span className="min-w-0 flex-1 break-words">
                    {!isDeck && <span className="block text-sm text-primary">{t(entry.cardType)}</span>}
                    <strong className="block whitespace-pre-wrap text-lg">{name}</strong>
                    <span className="block whitespace-pre-wrap text-muted-foreground">{isDeck ? entry.description : entry.back}</span>
                    {!isDeck && entry.cardType === "LISTENING" && (
                      <span className="block text-sm text-muted-foreground">{t("noAudio")}</span>
                    )}
                  </span>
                  {isDeck && <ChevronRight aria-hidden="true" className="size-5 shrink-0 text-primary" />}
                </button>
                <Button variant="outline" className="px-3" aria-label={t("editEntry", { name: actionName })}
                  onClick={() => setAction({ mode: "edit", entry })}><Pencil /></Button>
                <Button variant="outline" className="px-3" aria-label={t("deleteEntry", { name: actionName })}
                  onClick={() => setAction({ mode: "delete", entry })}><Trash2 /></Button>
              </li>
            );
          })}
        </ul>
      )}
    </section>
  );
}
