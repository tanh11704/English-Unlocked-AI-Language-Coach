import { act, renderHook } from "@testing-library/react";
import { StrictMode } from "react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import {
  busy,
  deferred,
  denied,
  FakeMediaRecorder,
  fakeStream,
  failWith,
  flushMicrotasks,
  installMedia,
  noDevice,
} from "@/test/mediaFakes";
import { MAX_RECORDING_SECONDS, useRecorder } from "./useRecorder";

describe("useRecorder", () => {
  beforeEach(() => vi.useFakeTimers());
  afterEach(() => {
    vi.useRealTimers();
    vi.unstubAllGlobals();
  });

  it("giới hạn bản ghi thử là 15 giây", () => {
    expect(MAX_RECORDING_SECONDS).toBe(15);
  });

  it("không hỗ trợ webm/opus (isTypeSupported) thì báo unsupported và không xin quyền", () => {
    const media = installMedia({ supported: false, getUserMedia: async () => fakeStream().stream });
    const { result } = renderHook(() => useRecorder());

    expect(FakeMediaRecorder.isTypeSupported).toHaveBeenCalledWith("audio/webm;codecs=opus");
    expect(result.current.status).toBe("unsupported");
    expect(media.getUserMedia).not.toHaveBeenCalled();
  });

  it("chưa xin quyền khi mới mở: ở trạng thái giới thiệu", () => {
    const media = installMedia({ getUserMedia: async () => fakeStream().stream });
    const { result } = renderHook(() => useRecorder());
    expect(result.current.status).toBe("intro");
    expect(media.getUserMedia).not.toHaveBeenCalled();
  });

  it("cho phép quyền thì sẵn sàng ghi", async () => {
    const media = installMedia({ getUserMedia: async () => fakeStream().stream });
    const { result } = renderHook(() => useRecorder());

    await act(() => result.current.requestPermission());

    expect(media.getUserMedia).toHaveBeenCalledWith({ audio: true });
    expect(result.current.status).toBe("ready");
  });

  it("bị từ chối thì denied; Thử lại vẫn bị chặn thì có phản hồi, không im lặng", async () => {
    const media = installMedia({ getUserMedia: denied });
    const { result } = renderHook(() => useRecorder());

    await act(() => result.current.requestPermission());
    expect(result.current.status).toBe("denied");
    expect(result.current.stillBlocked).toBe(false);

    await act(() => result.current.retry());
    expect(media.getUserMedia).toHaveBeenCalledTimes(2);
    expect(result.current.status).toBe("denied");
    expect(result.current.stillBlocked).toBe(true);
  });

  it("Thử lại sau khi người học bật quyền thì sẵn sàng", async () => {
    let allow = false;
    installMedia({ getUserMedia: () => (allow ? Promise.resolve(fakeStream().stream) : denied()) });
    const { result } = renderHook(() => useRecorder());

    await act(() => result.current.requestPermission());
    allow = true;
    await act(() => result.current.retry());

    expect(result.current.status).toBe("ready");
  });

  it("không có micro thì noDevice", async () => {
    installMedia({ getUserMedia: noDevice });
    const { result } = renderHook(() => useRecorder());
    await act(() => result.current.requestPermission());
    expect(result.current.status).toBe("noDevice");
  });

  it.each(["NotReadableError", "AbortError"])("%s (micro đang bị ứng dụng khác dùng) thì busy, không phải denied", async (name) => {
    installMedia({ getUserMedia: failWith(name) });
    const { result } = renderHook(() => useRecorder());
    await act(() => result.current.requestPermission());
    expect(result.current.status).toBe("busy");
  });

  it("busy: đóng ứng dụng kia rồi Thử lại thì sẵn sàng", async () => {
    let free = false;
    installMedia({ getUserMedia: () => (free ? Promise.resolve(fakeStream().stream) : busy()) });
    const { result } = renderHook(() => useRecorder());

    await act(() => result.current.requestPermission());
    free = true;
    await act(() => result.current.retry());

    expect(result.current.status).toBe("ready");
  });

  it.each([
    ["NotFoundError", "noDevice"],
    ["OverconstrainedError", "noDevice"],
    ["SecurityError", "recordError"],
    ["TypeError", "recordError"],
    ["SomethingNew", "recordError"],
  ])("%s không bị báo là micro đang tắt (denied) mà là %s", async (name, expected) => {
    installMedia({ getUserMedia: failWith(name) });
    const { result } = renderHook(() => useRecorder());
    await act(() => result.current.requestPermission());
    expect(result.current.status).toBe(expected);
  });

  it("lỗi không phải DOMException cũng không bị báo là denied", async () => {
    installMedia({ getUserMedia: () => Promise.reject(new Error("lạ")) });
    const { result } = renderHook(() => useRecorder());
    await act(() => result.current.requestPermission());
    expect(result.current.status).toBe("recordError");
  });

  it("recorder tự dừng giữa chừng: thoát trạng thái đang ghi, đồng hồ dừng, lần ghi sau chạy đúng tốc độ và không bị cắt sớm", async () => {
    installMedia({ getUserMedia: async () => fakeStream().stream });
    const { result } = renderHook(() => useRecorder());
    await act(() => result.current.requestPermission());

    act(() => result.current.start());
    act(() => vi.advanceTimersByTime(5_000));
    await act(async () => {
      FakeMediaRecorder.instances[0].endBySystem();
      await flushMicrotasks();
    });
    expect(result.current.status).toBe("recorded");
    act(() => vi.advanceTimersByTime(3_000));
    expect(result.current.elapsedSeconds).toBe(5);

    act(() => result.current.start());
    act(() => vi.advanceTimersByTime(3_000));
    expect(result.current.elapsedSeconds).toBe(3);
    await act(async () => vi.advanceTimersByTime(11_000));
    expect(result.current.status).toBe("recording");
    expect(result.current.elapsedSeconds).toBe(14);

    await act(async () => vi.advanceTimersByTime(1_000));
    expect(result.current.status).toBe("recorded");
    expect(result.current.autoStopped).toBe(true);
  });

  it("tự dừng ở 15 giây, Ghi lại, rồi recorder tự dừng ở giây 5: không báo nhầm là đã ghi đủ 15 giây", async () => {
    installMedia({ getUserMedia: async () => fakeStream().stream });
    const { result } = renderHook(() => useRecorder());
    await act(() => result.current.requestPermission());

    act(() => result.current.start());
    await act(async () => vi.advanceTimersByTime(15_000));
    expect(result.current.autoStopped).toBe(true);

    act(() => result.current.start());
    act(() => vi.advanceTimersByTime(5_000));
    await act(async () => {
      FakeMediaRecorder.instances[1].endBySystem();
      await flushMicrotasks();
    });

    expect(result.current.status).toBe("recorded");
    expect(result.current.autoStopped).toBe(false);
  });

  it("ghi bằng audio/webm;codecs=opus, đếm giây và tự dừng ở 15 giây", async () => {
    installMedia({ getUserMedia: async () => fakeStream().stream });
    const { result } = renderHook(() => useRecorder());
    await act(() => result.current.requestPermission());

    act(() => result.current.start());
    expect(result.current.status).toBe("recording");
    expect(FakeMediaRecorder.instances).toHaveLength(1);
    expect(FakeMediaRecorder.instances[0].options?.mimeType).toBe("audio/webm;codecs=opus");

    act(() => vi.advanceTimersByTime(6_000));
    expect(result.current.elapsedSeconds).toBe(6);

    await act(async () => vi.advanceTimersByTime(9_000));
    expect(result.current.status).toBe("recorded");
    expect(result.current.autoStopped).toBe(true);
    expect(result.current.audioUrl).toBe("blob:mic-check-1");
  });

  it("dừng thủ công thì có bản ghi, không đánh dấu tự dừng", async () => {
    installMedia({ getUserMedia: async () => fakeStream().stream });
    const { result } = renderHook(() => useRecorder());
    await act(() => result.current.requestPermission());

    act(() => result.current.start());
    act(() => vi.advanceTimersByTime(3_000));
    await act(async () => result.current.stop());

    expect(result.current.status).toBe("recorded");
    expect(result.current.autoStopped).toBe(false);
  });

  it("xóa bản ghi thì thu hồi blob URL và về sẵn sàng", async () => {
    const media = installMedia({ getUserMedia: async () => fakeStream().stream });
    const { result } = renderHook(() => useRecorder());
    await act(() => result.current.requestPermission());
    act(() => result.current.start());
    await act(async () => result.current.stop());

    act(() => result.current.discard());

    expect(media.revokeObjectURL).toHaveBeenCalledWith("blob:mic-check-1");
    expect(result.current.status).toBe("ready");
    expect(result.current.audioUrl).toBeUndefined();
    expect(result.current.deleted).toBe(true);
  });

  it("rời màn hình khi đang ghi: dừng ghi, tắt micro, thu hồi bản ghi, không gửi mạng", async () => {
    const { stream, track } = fakeStream();
    const media = installMedia({ getUserMedia: async () => stream });
    const { result, unmount } = renderHook(() => useRecorder());
    await act(() => result.current.requestPermission());
    act(() => result.current.start());

    expect(FakeMediaRecorder.instances).toHaveLength(1);
    unmount();
    await flushMicrotasks(); // sự kiện stop đến sau khi đã rời màn hình, như trình duyệt thật

    expect(FakeMediaRecorder.instances[0].state).toBe("inactive");
    expect(track.stop).toHaveBeenCalled();
    // Không được tạo blob URL mới sau khi rời màn hình (bản ghi không bị giữ lại).
    expect(media.createObjectURL).not.toHaveBeenCalled();
    expect(media.fetchSpy).not.toHaveBeenCalled();
  });

  it("rời màn hình khi đã có bản ghi: tắt micro và thu hồi blob URL", async () => {
    const { stream, track } = fakeStream();
    const media = installMedia({ getUserMedia: async () => stream });
    const { result, unmount } = renderHook(() => useRecorder());
    await act(() => result.current.requestPermission());
    act(() => result.current.start());
    await act(async () => result.current.stop());

    unmount();

    expect(track.stop).toHaveBeenCalled();
    expect(media.revokeObjectURL).toHaveBeenCalledWith("blob:mic-check-1");
  });

  it("H2: rời màn hình khi hộp thoại quyền đang mở, cấp quyền sau đó: micro vẫn bị tắt", async () => {
    const { stream, track } = fakeStream();
    const answer = deferred<MediaStream>();
    installMedia({ getUserMedia: () => answer.promise });
    const { result, unmount } = renderHook(() => useRecorder());

    let pending!: Promise<void>;
    act(() => {
      pending = result.current.requestPermission();
    });
    unmount();
    answer.resolve(stream);
    await act(() => pending);

    expect(track.stop).toHaveBeenCalled();
  });

  it("M1: trong StrictMode (dev) xin quyền xong vẫn giữ micro để ghi", async () => {
    const { stream, track } = fakeStream();
    installMedia({ getUserMedia: async () => stream });
    const { result } = renderHook(() => useRecorder(), { wrapper: StrictMode });

    await act(() => result.current.requestPermission());

    expect(result.current.status).toBe("ready");
    expect(track.stop).not.toHaveBeenCalled();
  });

  it("M1: trong StrictMode (dev) ghi rồi dừng thì có bản ghi", async () => {
    installMedia({ getUserMedia: async () => fakeStream().stream });
    const { result } = renderHook(() => useRecorder(), { wrapper: StrictMode });
    await act(() => result.current.requestPermission());

    act(() => result.current.start());
    await act(async () => result.current.stop());

    expect(result.current.status).toBe("recorded");
    expect(result.current.audioUrl).toBe("blob:mic-check-1");
  });

  it.each(["construct", "start"] as const)(
    "L4: MediaRecorder lỗi khi %s: báo lỗi ghi, tắt micro, không ném lỗi ra ngoài",
    async (failOn) => {
      const { stream, track } = fakeStream();
      installMedia({ failOn, getUserMedia: async () => stream });
      const { result } = renderHook(() => useRecorder());
      await act(() => result.current.requestPermission());

      expect(() => act(() => result.current.start())).not.toThrow();

      expect(result.current.status).toBe("recordError");
      expect(track.stop).toHaveBeenCalled();
    },
  );

  it("L4: sau lỗi ghi, Thử lại xin micro mới và sẵn sàng", async () => {
    const media = installMedia({ failOn: "start", getUserMedia: async () => fakeStream().stream });
    const { result } = renderHook(() => useRecorder());
    await act(() => result.current.requestPermission());
    act(() => result.current.start());

    FakeMediaRecorder.failOn = null;
    await act(() => result.current.retry());

    expect(media.getUserMedia).toHaveBeenCalledTimes(2);
    expect(result.current.status).toBe("ready");
  });
});
