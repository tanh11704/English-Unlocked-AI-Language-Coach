"use client";

import { Mic, Square } from "lucide-react";
import { useTranslations } from "next-intl";
import { useEffect, useRef } from "react";
import { Button } from "@/components/ui/button";
import { micCheckSample } from "@/content/micCheck";
import { MAX_RECORDING_SECONDS, type RecorderStatus, useRecorder } from "./useRecorder";

function clock(seconds: number) {
  return `${Math.floor(seconds / 60)}:${String(seconds % 60).padStart(2, "0")}`;
}

function Notice({ title, children }: { title: string; children: React.ReactNode }) {
  return (
    <section className="flex flex-col gap-3 rounded-xl border border-border bg-surface p-6">
      <h2 className="text-lg font-bold">{title}</h2>
      {children}
    </section>
  );
}

export function MicCheck() {
  const t = useTranslations("micCheck");
  const recorder = useRecorder();
  const audioRef = useRef<HTMLAudioElement>(null);
  const { status } = recorder;

  // Nút chính của mỗi bước. Khi bước đổi, focus chuyển sang đó để người dùng bàn phím
  // và trình đọc màn hình không bị rơi về đầu trang khi nút cũ biến mất.
  const primaryRef = useRef<HTMLButtonElement>(null);
  const previousStatus = useRef<RecorderStatus>(status);
  useEffect(() => {
    const from = previousStatus.current;
    previousStatus.current = status;
    if (from === status || from === "checking") return;
    primaryRef.current?.focus();
  }, [status]);

  const sample = (
    <div className="flex flex-col gap-2 rounded-xl border border-border bg-surface p-6">
      <p className="text-base">{t("instruction")}</p>
      <p lang={micCheckSample.lang} className="text-3xl font-bold">
        {micCheckSample.text}
      </p>
      <p lang={micCheckSample.meaning.lang} className="text-base text-muted-foreground">
        {micCheckSample.meaning.text}
      </p>
      <p className="text-sm text-muted-foreground">{t("blankHint")}</p>
      <p className="text-sm text-muted-foreground">{t("anyLanguage")}</p>
    </div>
  );

  return (
    <div className="flex flex-col gap-6">
      <h1 className="text-2xl font-bold">{t("title")}</h1>

      {status === "unsupported" && (
        <Notice title={t("unsupportedTitle")}>
          <p>{t("unsupportedBody")}</p>
          <p className="text-muted-foreground">{t("otherParts")}</p>
        </Notice>
      )}

      {(status === "intro" || status === "requesting") && (
        <section className="flex flex-col gap-4">
          <p>{t("intro")}</p>
          {status === "requesting" && <p role="status">{t("requesting")}</p>}
          <div>
            <Button
              type="button"
              onClick={recorder.requestPermission}
              disabled={status === "requesting"}
            >
              <Mic aria-hidden="true" />
              {t("allow")}
            </Button>
          </div>
        </section>
      )}

      {status === "denied" && (
        <Notice title={t("deniedTitle")}>
          <p>{t("deniedBody")}</p>
          {recorder.stillBlocked && <p role="status">{t("stillBlocked")}</p>}
          <p className="text-muted-foreground">{t("otherParts")}</p>
          <div>
            <Button ref={primaryRef} type="button" onClick={recorder.retry}>
              {t("retry")}
            </Button>
          </div>
        </Notice>
      )}

      {status === "recordError" && (
        <Notice title={t("recordErrorTitle")}>
          <p>{t("recordErrorBody")}</p>
          <div>
            <Button ref={primaryRef} type="button" onClick={recorder.retry}>
              {t("retry")}
            </Button>
          </div>
        </Notice>
      )}

      {status === "busy" && (
        <Notice title={t("busyTitle")}>
          <p>{t("busyBody")}</p>
          <div>
            <Button ref={primaryRef} type="button" onClick={recorder.retry}>
              {t("retry")}
            </Button>
          </div>
        </Notice>
      )}

      {status === "noDevice" && (
        <Notice title={t("noDeviceTitle")}>
          <p>{t("noDeviceBody")}</p>
          <div>
            <Button ref={primaryRef} type="button" onClick={recorder.retry}>
              {t("retry")}
            </Button>
          </div>
        </Notice>
      )}

      {(status === "ready" || status === "recording" || status === "recorded") && (
        <>
          {sample}

          {status === "ready" && (
            <div className="flex flex-col gap-3">
              {recorder.deleted && <p role="status">{t("deleted")}</p>}
              <div>
                <Button ref={primaryRef} type="button" onClick={recorder.start} className="min-h-14 px-6 text-lg">
                  <Mic aria-hidden="true" />
                  {t("start")}
                </Button>
              </div>
            </div>
          )}

          {status === "recording" && (
            <div className="flex flex-col gap-3">
              <p role="status" className="sr-only">
                {t("recordingStarted")}
              </p>
              <p role="timer" aria-live="off" className="text-lg font-semibold tabular-nums">
                {t("recording", {
                  elapsed: clock(recorder.elapsedSeconds),
                  max: clock(MAX_RECORDING_SECONDS),
                })}
              </p>
              <div>
                <Button ref={primaryRef} type="button" onClick={recorder.stop} className="min-h-14 px-6 text-lg">
                  <Square aria-hidden="true" />
                  {t("stop")}
                </Button>
              </div>
            </div>
          )}

          {status === "recorded" && (
            <div className="flex flex-col gap-3">
              <p role="status">
                {recorder.autoStopped ? t("autoStopped", { seconds: MAX_RECORDING_SECONDS }) : t("stopped")}
              </p>
              <audio ref={audioRef} src={recorder.audioUrl} preload="auto" />
              <div className="flex flex-wrap gap-3">
                <Button ref={primaryRef} type="button" onClick={() => void audioRef.current?.play().catch(() => {})}>
                  {t("play")}
                </Button>
                <Button type="button" variant="outline" onClick={recorder.start}>
                  {t("again")}
                </Button>
                <Button type="button" variant="outline" onClick={recorder.discard}>
                  {t("delete")}
                </Button>
              </div>
              <p className="text-sm text-muted-foreground">{t("localOnly")}</p>
            </div>
          )}
        </>
      )}
    </div>
  );
}
