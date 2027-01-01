import type { QueryClient } from "@tanstack/react-query";
import { leavingPage } from "@/lib/leavingPage";

export const SESSION_CLEARED_HEADER = "X-EU-Session-Cleared";
const channelName = "eu-logout";

// Dùng cùng một đối tượng để tab gửi không tự nhận lại sự kiện.
let channel: BroadcastChannel | null = null;

function openChannel() {
  try {
    return typeof BroadcastChannel === "undefined" ? null : new BroadcastChannel(channelName);
  } catch {
    return null;
  }
}

export function notifyLogout() {
  if (channel) {
    channel.postMessage("logout");
  } else {
    // Chỉ phát tín hiệu giữa các tab, không lưu thông tin người học.
    try {
      localStorage.setItem(channelName, String(Date.now()));
    } catch {
      // Trình duyệt có thể chặn storage. Tab hiện tại vẫn phải về đăng nhập.
    }
  }
}

export function listenForLogout(client: QueryClient) {
  function signedOut() {
    client.clear();
    if (window.location.pathname === "/login") return;
    // Phiên đã xóa: không để nội dung chưa lưu giữ hồ sơ lại trên màn hình.
    leavingPage.allowed = true;
    window.location.replace("/login");
  }

  channel = openChannel();
  if (channel) {
    channel.onmessage = (event) => {
      if (event.data === "logout") signedOut();
    };
    return () => {
      channel?.close();
      channel = null;
    };
  }

  function onStorage(event: StorageEvent) {
    if (event.key === channelName) signedOut();
  }
  window.addEventListener("storage", onStorage);
  return () => window.removeEventListener("storage", onStorage);
}
