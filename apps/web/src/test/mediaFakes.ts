import { vi } from "vitest";

export class FakeTrack {
  stop = vi.fn();
}

export function fakeStream() {
  const track = new FakeTrack();
  return { track, stream: { getTracks: () => [track], getAudioTracks: () => [track] } as unknown as MediaStream };
}

/** MediaRecorder giả: phát dataavailable rồi stop khi gọi stop(), hỗ trợ cả on* lẫn addEventListener. */
export class FakeMediaRecorder extends EventTarget {
  static supported = true;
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
    FakeMediaRecorder.instances.push(this);
  }

  start() {
    this.state = "recording";
  }

  stop() {
    if (this.state === "inactive") return;
    this.state = "inactive";
    const data = Object.assign(new Event("dataavailable"), { data: new Blob(["audio"], { type: "audio/webm" }) });
    this.ondataavailable?.(data);
    this.dispatchEvent(data);
    const stop = new Event("stop");
    this.onstop?.(stop);
    this.dispatchEvent(stop);
  }
}

export function installMedia({ supported = true, getUserMedia }: { supported?: boolean; getUserMedia: () => Promise<MediaStream> }) {
  FakeMediaRecorder.supported = supported;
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
