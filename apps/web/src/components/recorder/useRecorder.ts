"use client";

import { useCallback, useEffect, useRef, useState } from "react";

export const MAX_RECORDING_SECONDS = 15;
export const RECORDING_MIME_TYPE = "audio/webm;codecs=opus";

export type RecorderStatus =
  | "checking"
  | "unsupported"
  | "intro"
  | "requesting"
  | "denied"
  | "noDevice"
  | "busy"
  | "ready"
  | "recording"
  | "recorded"
  | "recordError";

export type Recorder = {
  status: RecorderStatus;
  elapsedSeconds: number;
  audioUrl?: string;
  autoStopped: boolean;
  stillBlocked: boolean;
  deleted: boolean;
  requestPermission: () => Promise<void>;
  retry: () => Promise<void>;
  start: () => void;
  stop: () => void;
  discard: () => void;
};

function isRecordingSupported(): boolean {
  return (
    typeof MediaRecorder !== "undefined" &&
    typeof MediaRecorder.isTypeSupported === "function" &&
    MediaRecorder.isTypeSupported(RECORDING_MIME_TYPE) &&
    typeof navigator !== "undefined" &&
    !!navigator.mediaDevices?.getUserMedia
  );
}

/**
 * Ghi âm thử chỉ trên máy: audio nằm trong blob URL, không upload, không log.
 * Rời màn hình thì dừng ghi, tắt micro và thu hồi bản ghi, kể cả khi quyền được cấp sau khi đã rời.
 */
export function useRecorder(): Recorder {
  const [status, setStatus] = useState<RecorderStatus>("checking");
  const [elapsedSeconds, setElapsedSeconds] = useState(0);
  const [audioUrl, setAudioUrl] = useState<string>();
  const [autoStopped, setAutoStopped] = useState(false);
  const [stillBlocked, setStillBlocked] = useState(false);
  const [deleted, setDeleted] = useState(false);

  const streamRef = useRef<MediaStream | null>(null);
  const recorderRef = useRef<MediaRecorder | null>(null);
  const urlRef = useRef<string | undefined>(undefined);
  const timerRef = useRef<ReturnType<typeof setInterval> | null>(null);
  const secondsRef = useRef(0);
  const autoRef = useRef(false);
  // false sau khi rời màn hình. StrictMode (dev) chạy cleanup rồi mount lại nên effect phải bật lại.
  const aliveRef = useRef(false);

  const clearTimer = () => {
    if (timerRef.current) clearInterval(timerRef.current);
    timerRef.current = null;
  };

  const revokeUrl = () => {
    if (urlRef.current) URL.revokeObjectURL(urlRef.current);
    urlRef.current = undefined;
  };

  const releaseStream = () => {
    streamRef.current?.getTracks().forEach((track) => track.stop());
    streamRef.current = null;
  };

  // Kiểm tra trên client để server và lần render đầu khớp nhau.
  useEffect(() => {
    aliveRef.current = true;
    setStatus(isRecordingSupported() ? "intro" : "unsupported");
    return () => {
      aliveRef.current = false;
      clearTimer();
      if (recorderRef.current?.state === "recording") recorderRef.current.stop();
      recorderRef.current = null;
      revokeUrl();
      releaseStream();
    };
  }, []);

  const acquire = useCallback(async (isRetry: boolean) => {
    releaseStream();
    setStatus("requesting");
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true });
      if (!aliveRef.current) {
        // Người học đã rời màn hình trong lúc trình duyệt hỏi quyền: tắt micro ngay.
        stream.getTracks().forEach((track) => track.stop());
        return;
      }
      streamRef.current = stream;
      setStillBlocked(false);
      setStatus("ready");
    } catch (error) {
      if (!aliveRef.current) return;
      const name = error instanceof DOMException ? error.name : "";
      if (name === "NotAllowedError") {
        setStillBlocked(isRetry);
        setStatus("denied");
      } else if (name === "NotFoundError" || name === "OverconstrainedError") {
        setStatus("noDevice");
      } else if (name === "NotReadableError" || name === "AbortError") {
        // Quyền đã có nhưng phần cứng đang bị ứng dụng khác giữ.
        setStatus("busy");
      } else {
        // Lỗi lạ: không đổ cho quyền, cho thử lại.
        setStatus("recordError");
      }
    }
  }, []);

  const finish = useCallback((auto: boolean) => {
    clearTimer();
    autoRef.current = auto;
    if (recorderRef.current?.state === "recording") recorderRef.current.stop();
  }, []);

  const start = useCallback(() => {
    const stream = streamRef.current;
    if (!stream) return;
    clearTimer();
    revokeUrl();
    setAudioUrl(undefined);

    const chunks: Blob[] = [];
    try {
      const recorder = new MediaRecorder(stream, { mimeType: RECORDING_MIME_TYPE });
      recorder.addEventListener("dataavailable", (e) => {
        if (e.data.size > 0) chunks.push(e.data);
      });
      recorder.addEventListener("stop", () => {
        // Có thể do trình duyệt tự dừng (track kết thúc), không qua finish(): luôn dừng đồng hồ.
        clearTimer();
        // Sự kiện đến sau khi đã rời màn hình: bỏ dữ liệu, không tạo URL.
        if (!aliveRef.current) return;
        urlRef.current = URL.createObjectURL(new Blob(chunks, { type: RECORDING_MIME_TYPE }));
        setAudioUrl(urlRef.current);
        setAutoStopped(autoRef.current);
        setStatus("recorded");
      });
      recorder.start();
      recorderRef.current = recorder;
    } catch {
      // Ví dụ track đã kết thúc hoặc thiết bị từ chối cấu hình: báo lỗi, tắt micro, cho thử lại.
      recorderRef.current = null;
      releaseStream();
      setStatus("recordError");
      return;
    }

    secondsRef.current = 0;
    setElapsedSeconds(0);
    setDeleted(false);
    autoRef.current = false;
    setAutoStopped(false);
    setStatus("recording");
    timerRef.current = setInterval(() => {
      secondsRef.current += 1;
      setElapsedSeconds(secondsRef.current);
      if (secondsRef.current >= MAX_RECORDING_SECONDS) finish(true);
    }, 1000);
  }, [finish]);

  const discard = useCallback(() => {
    revokeUrl();
    setAudioUrl(undefined);
    setDeleted(true);
    setStatus("ready");
  }, []);

  return {
    status,
    elapsedSeconds,
    audioUrl,
    autoStopped,
    stillBlocked,
    deleted,
    requestPermission: () => acquire(false),
    retry: () => acquire(true),
    start,
    stop: () => finish(false),
    discard,
  };
}
