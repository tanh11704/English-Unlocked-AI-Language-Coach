import { render, waitFor } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";
import { ServiceWorkerRegistrar } from "./ServiceWorkerRegistrar";

function installServiceWorker() {
  const register = vi.fn(async () => ({}) as ServiceWorkerRegistration);
  Object.defineProperty(navigator, "serviceWorker", { configurable: true, value: { register } });
  return register;
}

describe("ServiceWorkerRegistrar", () => {
  afterEach(() => vi.unstubAllEnvs());

  it("bản production đăng ký /sw.js cho toàn app", async () => {
    vi.stubEnv("NODE_ENV", "production");
    const register = installServiceWorker();
    render(<ServiceWorkerRegistrar />);
    await waitFor(() => expect(register).toHaveBeenCalledWith("/sw.js", { scope: "/" }));
  });

  it("khi dev không đăng ký, để không cache nhầm code đang sửa", async () => {
    vi.stubEnv("NODE_ENV", "development");
    const register = installServiceWorker();
    render(<ServiceWorkerRegistrar />);
    await new Promise((r) => setTimeout(r, 0));
    expect(register).not.toHaveBeenCalled();
  });
});
