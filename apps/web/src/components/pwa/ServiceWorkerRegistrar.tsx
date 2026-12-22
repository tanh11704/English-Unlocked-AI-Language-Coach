"use client";

import { useEffect } from "react";

/** Chỉ đăng ký ở production để dev không bị cache nhầm code đang sửa. */
export function ServiceWorkerRegistrar() {
  useEffect(() => {
    if (process.env.NODE_ENV !== "production" || !("serviceWorker" in navigator)) return;
    navigator.serviceWorker.register("/sw.js", { scope: "/" }).catch(() => {
      // Không có SW thì app vẫn chạy bình thường, chỉ không cài được.
    });
  }, []);
  return null;
}
