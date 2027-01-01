"use client";

import { useEffect, useId, useLayoutEffect, useRef, useState } from "react";
import { useTranslations } from "next-intl";
import { Button } from "@/components/ui/button";
import { leavingPage } from "@/lib/leavingPage";

/**
 * Hỏi trước khi mất nội dung chưa lưu: bấm liên kết trong app, nút có `data-leaves-page` (Đăng xuất), tải lại hoặc đóng trang, và nút Hủy qua `confirm`.
 * Chưa chặn nút Back của trình duyệt.
 */
export function useUnsavedChanges() {
  const [dirty, setDirty] = useState(false);
  const [discard, setDiscard] = useState<() => void>();

  useEffect(() => {
    if (!dirty) return;
    function click(event: MouseEvent) {
      if (leavingPage.allowed || event.button || event.metaKey || event.ctrlKey || event.shiftKey || event.altKey) return;
      const link = event.target instanceof Element ? event.target.closest<HTMLElement>("a[href], [data-leaves-page]") : null;
      if (!link) return;
      if (link instanceof HTMLAnchorElement) {
        if (link.target && link.target !== "_self") return;
        // Liên kết về chính trang này không làm mất form.
        if (link.origin === location.origin && link.pathname === location.pathname) return;
      }
      event.preventDefault();
      event.stopImmediatePropagation();
      setDiscard(() => () => {
        leavingPage.allowed = true;
        link.click();
        leavingPage.allowed = false;
      });
    }
    const unload = (event: BeforeUnloadEvent) => { if (!leavingPage.allowed) event.preventDefault(); };
    // Bắt ở window để chạy trước trình xử lý của next/link.
    window.addEventListener("click", click, true);
    window.addEventListener("beforeunload", unload);
    return () => {
      window.removeEventListener("click", click, true);
      window.removeEventListener("beforeunload", unload);
    };
  }, [dirty]);

  return {
    setDirty,
    /** Chạy `action` ngay nếu chưa sửa gì, ngược lại hỏi trước. */
    confirm: (action: () => void) => dirty ? setDiscard(() => action) : action(),
    dialog: discard && (
      <DiscardDialog keep={() => setDiscard(undefined)} discard={() => { setDiscard(undefined); discard(); }} />
    ),
  };
}

function DiscardDialog({ keep, discard }: { keep: () => void; discard: () => void }) {
  const t = useTranslations("unsaved");
  const id = useId();
  const ref = useRef<HTMLDialogElement>(null);
  useLayoutEffect(() => {
    const dialog = ref.current;
    dialog?.showModal();
    // Đóng trước khi gỡ để trình duyệt trả focus về chỗ đang sửa.
    return () => dialog?.close();
  }, []);

  return (
    <dialog ref={ref} role="alertdialog" aria-labelledby={`${id}-title`} aria-describedby={`${id}-body`}
      onCancel={(event) => { event.preventDefault(); keep(); }}
      className="m-auto w-[calc(100%-2rem)] max-w-sm rounded-2xl border border-border bg-surface p-6 text-foreground shadow-lg backdrop:bg-background/80">
      <h2 id={`${id}-title`} className="text-lg font-bold">{t("title")}</h2>
      <p id={`${id}-body`} className="mt-2">{t("body")}</p>
      <div className="mt-5 grid gap-2">
        <Button type="button" onClick={keep}>{t("keep")}</Button>
        <Button type="button" variant="outline" onClick={discard}>{t("discard")}</Button>
      </div>
    </dialog>
  );
}
