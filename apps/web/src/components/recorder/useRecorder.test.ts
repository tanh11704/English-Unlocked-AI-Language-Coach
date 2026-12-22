import { act, renderHook } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { denied, FakeMediaRecorder, fakeStream, installMedia, noDevice } from "@/test/mediaFakes";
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

    act(() => vi.advanceTimersByTime(9_000));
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
    act(() => result.current.stop());

    expect(result.current.status).toBe("recorded");
    expect(result.current.autoStopped).toBe(false);
  });

  it("xóa bản ghi thì thu hồi blob URL và về sẵn sàng", async () => {
    const media = installMedia({ getUserMedia: async () => fakeStream().stream });
    const { result } = renderHook(() => useRecorder());
    await act(() => result.current.requestPermission());
    act(() => result.current.start());
    act(() => result.current.stop());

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

    expect(FakeMediaRecorder.instances[0].state).toBe("inactive");
    expect(track.stop).toHaveBeenCalled();
    expect(media.revokeObjectURL).toHaveBeenCalledWith("blob:mic-check-1");
    expect(media.fetchSpy).not.toHaveBeenCalled();
  });

  it("rời màn hình khi đã có bản ghi: tắt micro và thu hồi blob URL", async () => {
    const { stream, track } = fakeStream();
    const media = installMedia({ getUserMedia: async () => stream });
    const { result, unmount } = renderHook(() => useRecorder());
    await act(() => result.current.requestPermission());
    act(() => result.current.start());
    act(() => result.current.stop());

    unmount();

    expect(track.stop).toHaveBeenCalled();
    expect(media.revokeObjectURL).toHaveBeenCalledWith("blob:mic-check-1");
  });
});
