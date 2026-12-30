import { afterEach, describe, expect, it, vi } from "vitest";
import { calledRequest, json, mockFetch, problem } from "@/test/fetchMock";
import { bffUrl, customFetch } from "./client";
import { ApiError } from "./errors";

const me = () => customFetch<{ displayName: string }>("/api/v1/me");
const expired = () => problem(401, "UNAUTHENTICATED");
const refreshed = () => new Response(null, { status: 204 });
const profile = () => json(200, { displayName: "An" });

function expectRefresh(fn: ReturnType<typeof mockFetch>, index: number) {
  const request = calledRequest(fn, index);
  expect(request.method).toBe("POST");
  expect(request.url).toBe(bffUrl("/auth/refresh"));
}

describe("tự làm mới phiên qua BFF", () => {
  afterEach(() => vi.unstubAllGlobals());

  it("401 rồi refresh thành công thì gửi lại đúng request một lần", async () => {
    const fn = mockFetch(expired(), refreshed(), profile());
    const data = await me();
    expect(data.displayName).toBe("An");
    expect(fn).toHaveBeenCalledTimes(3);
    expectRefresh(fn, 1);
    expect(calledRequest(fn, 2).url).toBe(bffUrl("/api/v1/me"));
    expect(calledRequest(fn, 2).method).toBe("GET");
  });

  it("hai request đồng thời chỉ refresh một lần và đều được thử lại", async () => {
    const fn = mockFetch(expired(), expired(), refreshed(), profile(), profile());
    const results = await Promise.all([me(), me()]);
    expect(results.map((data) => data.displayName)).toEqual(["An", "An"]);
    expect(fn).toHaveBeenCalledTimes(5);
    expectRefresh(fn, 2);
  });

  it("401 về muộn sau khi đã đổi token không gây refresh lần hai", async () => {
    let release!: (response: Response) => void;
    const delayed = new Promise<Response>((resolve) => { release = resolve; });
    const fn = mockFetch(expired(), refreshed(), profile(), profile()).mockImplementationOnce(() => delayed);
    const slow = me();
    const fast = await me();
    release(expired());
    const late = await slow;
    expect([fast.displayName, late.displayName]).toEqual(["An", "An"]);
    expect(fn).toHaveBeenCalledTimes(5);
    expectRefresh(fn, 2);
  });

  it("refresh bị từ chối thì dừng và ném ApiError 401", async () => {
    const fn = mockFetch(expired(), expired());
    await expect(me()).rejects.toMatchObject({ status: 401, errorCode: "UNAUTHENTICATED" });
    expect(fn).toHaveBeenCalledTimes(2);
    expectRefresh(fn, 1);
  });

  it("request thử lại vẫn 401 thì dừng", async () => {
    const fn = mockFetch(expired(), refreshed(), expired());
    await expect(me()).rejects.toBeInstanceOf(ApiError);
    expect(fn).toHaveBeenCalledTimes(3);
    expectRefresh(fn, 1);
  });

  it("không refresh khi BFF trả 502", async () => {
    const fn = mockFetch(problem(502, "INTERNAL_ERROR"));
    await expect(me()).rejects.toMatchObject({ status: 502, errorCode: "INTERNAL_ERROR" });
    expect(fn).toHaveBeenCalledTimes(1);
  });
});
