import { vi } from "vitest";

export class FakeTrack {
  stop = vi.fn();
}

export function fakeStream() {
  const track = new FakeTrack();
  return { track, stream: { getTracks: () => [track], getAudioTracks: () => [track] } as unknown as MediaStream };
}

/**
 * MediaRecorder giả. Như trình duyệt thật, dataavailable và stop đến bất đồng bộ (microtask) sau stop().
 * Hỗ trợ cả on* lẫn addEventListener. failOn giả lập lỗi khi tạo hoặc khi start().
 */
export class FakeMediaRecorder extends EventTarget {
  static supported = true;
  static failOn: "construct" | "start" | null = null;
  static instances: FakeMediaRecorder[] = [];
  static isTypeSupported = vi.fn((type: string) => FakeMediaRecorder.supported && type === "audio/webm;codecs=opus");

  state: "inactive" | "recording" = "inactive";
  ondataavailable: ((e: Event & { data: Blob }) => void) | null = null;
  onstop: ((e: Event) => void) | null = null;

  constructor(
    readonly stream: MediaStream,
    readonly options?: MediaRecorderOptions,
  ) {
    super();
    if (FakeMediaRecorder.failOn === "construct") throw new DOMException("bad options", "NotSupportedError");
    FakeMediaRecorder.instances.push(this);
  }

  start() {
    if (FakeMediaRecorder.failOn === "start") throw new DOMException("track ended", "InvalidStateError");
    this.state = "recording";
  }

  stop() {
    if (this.state === "inactive") return;
    this.emitStop();
  }

  /** Trình duyệt tự dừng (ví dụ track kết thúc khi tai nghe Bluetooth ngắt), không qua stop(). */
  endBySystem() {
    this.emitStop();
  }

  private emitStop() {
    this.state = "inactive";
    queueMicrotask(() => {
      const data = Object.assign(new Event("dataavailable"), { data: new Blob(["audio"], { type: "audio/webm" }) });
      this.ondataavailable?.(data);
      this.dispatchEvent(data);
      const stop = new Event("stop");
      this.onstop?.(stop);
      this.dispatchEvent(stop);
    });
  }
}

export function installMedia({
  supported = true,
  failOn = null,
  getUserMedia,
}: {
  supported?: boolean;
  failOn?: (typeof FakeMediaRecorder)["failOn"];
  getUserMedia: () => Promise<MediaStream>;
}) {
  FakeMediaRecorder.supported = supported;
  FakeMediaRecorder.failOn = failOn;
  FakeMediaRecorder.instances = [];
  FakeMediaRecorder.isTypeSupported.mockClear();
  vi.stubGlobal("MediaRecorder", FakeMediaRecorder);
  const gum = vi.fn(getUserMedia);
  Object.defineProperty(navigator, "mediaDevices", { configurable: true, value: { getUserMedia: gum } });
  const createObjectURL = vi.fn(() => "blob:mic-check-1");
  const revokeObjectURL = vi.fn();
  Object.assign(URL, { createObjectURL, revokeObjectURL });
  const fetchSpy = vi.fn();
  vi.stubGlobal("fetch", fetchSpy);
  return { getUserMedia: gum, createObjectURL, revokeObjectURL, fetchSpy };
}

export const denied = () => Promise.reject(new DOMException("denied", "NotAllowedError"));
export const noDevice = () => Promise.reject(new DOMException("none", "NotFoundError"));
/** Micro đang bị ứng dụng khác giữ. */
export const busy = () => Promise.reject(new DOMException("busy", "NotReadableError"));
export const failWith = (name: string) => () => Promise.reject(new DOMException("x", name));

/** Promise do test tự resolve, để giả lập người học trả lời hộp thoại quyền sau một lúc. */
export function deferred<T>() {
  let resolve!: (value: T) => void;
  const promise = new Promise<T>((r) => (resolve = r));
  return { promise, resolve };
}

/** Chờ các microtask đang xếp hàng (sự kiện của MediaRecorder giả). */
export const flushMicrotasks = () => new Promise<void>((r) => queueMicrotask(r));
