# EUALC-23 · Next.js web shell + PWA

[Task](https://tanh11704.atlassian.net/browse/EUALC-23) thuộc Foundation & Platform. Web (EUALC-23) và iOS (EUALC-123) làm song song.
Xem [OpenAPI](../../api/API_SPEC.yaml), [EUALC-24](EUALC-24.md) và [quy ước web](../../apps/web/AGENTS.md).

## Phạm vi

- AC-1: shell 5 tab (Trang chủ · Học · Luyện AI · Tiến độ · Cá nhân), trang tạm không có số liệu giả. Theme sáng/tối lưu trong cookie `eu_theme` và được render phía server.
- Design tokens: nguồn là `packages/design-tokens/tokens.json`. Chạy `pnpm --dir apps/web tokens` để sinh `tokens.css`, không sửa tay file CSS. Swift constant cho iOS thuộc EUALC-123.
- AC-2: next-intl VI/EN, mặc định `vi`, không theo `Accept-Language`. Người học chọn ở trang Cá nhân; lựa chọn lưu trong cookie `NEXT_LOCALE` (Path=/, SameSite=Lax, 1 năm, chỉ `vi`/`en`). Màn đăng nhập chưa có bộ chọn. Lint chặn chuỗi cứng trong JSX và trong `aria-label`, `placeholder`, `alt`, `title`.
- AC-3: BFF `/bff`. Proxy chỉ cho phép `GET api/v1/me`. Request thay đổi dữ liệu phải có `Origin` cùng origin. Token nằm trong cookie httpOnly `eu_access` (Path=/) và `eu_refresh` (Path=/bff/auth).
  - Lỗi do BFF trả dùng `INVALID_REQUEST`. Không gọi được backend thì trả 502 với `INTERNAL_ERROR`.
  - **Đăng xuất hiện chỉ xóa cookie.** Refresh token vẫn còn hiệu lực ở backend cho tới khi xong AC3 của EUALC-24.
- AC-4: manifest (chuỗi lấy từ `messages/vi.json`, luôn là tiếng Việt vì manifest không đổi theo cookie), icon (sinh bằng `pnpm --dir apps/web icons`) và `public/sw.js`.
  - Service worker chỉ cache `/_next/static/` và `/icons/`. Không cache `/bff`, trang HTML hay request khác origin.
  - Trang `/mic-check` cho ghi thử tối đa 15 giây bằng `audio/webm;codecs=opus`. Hỗ trợ được nhận biết bằng `MediaRecorder.isTypeSupported`.
  - Bản ghi chỉ nằm trong blob URL, không upload, không log. Rời trang thì dừng ghi, tắt micro và thu hồi blob URL.

## Cấu hình

| Biến | Mặc định | Ý nghĩa |
|---|---|---|
| `API_URL` | `http://localhost:8080` | Backend mà BFF gọi. Chỉ đọc ở server |
| `APP_ORIGIN` | origin của request | Origin hợp lệ cho request thay đổi dữ liệu, dùng khi chạy sau reverse proxy |

## Thử trên Android thật

Micro và service worker chỉ chạy trên HTTPS hoặc `localhost`. Vì vậy hãy cho điện thoại gọi `localhost` của máy dev qua USB, không mở bằng IP LAN.

1. Trên điện thoại, bật Developer options và USB debugging, rồi cắm cáp vào máy dev.
2. Trên máy dev, build và chạy bản production, vì service worker chỉ đăng ký ở production:
   `mise exec -- pnpm --dir apps/web build && mise exec -- pnpm --dir apps/web start`
   Backend chạy theo hướng dẫn của [EUALC-24](EUALC-24.md).
3. Mở `chrome://inspect/#devices` trên Chrome desktop. Chọn **Port forwarding…** và thêm `3000` → `localhost:3000`, bật **Enable port forwarding**. Có thể dùng `adb reverse tcp:3000 tcp:3000` thay cho bước này.
4. Trên Chrome Android, mở `http://localhost:3000` rồi đăng nhập.
5. Kiểm tra cài đặt: menu ⋮ phải có **Cài đặt ứng dụng** (hoặc **Thêm vào màn hình chính**). Cài xong, app mở ở chế độ standalone với icon micro. Trên desktop có thể xem lỗi installability ở DevTools → Application → Manifest.
6. Kiểm tra micro, cả trong tab Chrome lẫn trong PWA đã cài, vì đường bật lại quyền ở hai nơi khác nhau:
   - Chạm **Thử micro** → **Cho phép micro** → **Bắt đầu ghi**. Đồng hồ chạy tới `0:15` thì tự dừng. **Nghe lại** phải phát được giọng mình.
   - Rời trang khi đang ghi: biểu tượng micro của Android phải tắt.
   - Từ chối quyền: thấy "Micro đang tắt". Bật lại quyền theo hướng dẫn rồi chạm **Thử lại**. Ghi lại các bước bật quyền thực tế để người dạy duyệt microcopy.
7. Ở DevTools → Application → Cache Storage, chỉ được thấy `eu-static-v1` chứa asset `/_next/static/` và `/icons/`. Không được có `/bff` hay trang HTML.

## Kiểm thử

- Từ root: `mise exec -- pnpm --dir apps/web test` (Vitest), `lint`, `exec tsc --noEmit`, `build`.
- Contrast token (chữ ≥ 4.5:1, focus ring ≥ 3:1) và việc `tokens.css` khớp `tokens.json` đều được kiểm tự động. Màu vẫn cần xem lại bằng mắt.
- Chưa kiểm tự động được: ghi âm thật (Chromium headless trên macOS không cấp micro), cài PWA, và bật lại quyền trên Android. Các phần này kiểm thủ công theo mục trên.
- Microcopy màn thử micro lấy từ đánh giá của english-teacher. Người dạy cần rà theo góc nhìn người học A0.
