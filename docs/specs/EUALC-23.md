# EUALC-23 · Next.js web shell + PWA

[Task](https://tanh11704.atlassian.net/browse/EUALC-23) thuộc Foundation & Platform. Web (EUALC-23) và iOS (EUALC-123) làm song song.
Xem [OpenAPI](../../api/API_SPEC.yaml), [EUALC-24](EUALC-24.md) và [quy ước web](../../apps/web/AGENTS.md).

## Phạm vi

- AC-1: shell 5 tab (Trang chủ · Học · Luyện AI · Tiến độ · Cá nhân), trang tạm không có số liệu giả. Theme sáng/tối lưu trong cookie `eu_theme` và được render phía server.
- Design tokens: nguồn là `packages/design-tokens/tokens.json`. Chạy `pnpm --dir apps/web tokens` để sinh `tokens.css`, không sửa tay file CSS. Swift constant cho iOS thuộc EUALC-123.
- Trang Cá nhân hiển thị tên người học, cho thử lại khi tải lỗi và đăng xuất trên thiết bị hiện tại. Xem [phiên đăng nhập web](EUALC-138.md).
- AC-2: next-intl VI/EN, mặc định `vi`, không theo `Accept-Language`. Người học chọn ở trang Cá nhân; lựa chọn lưu trong cookie `NEXT_LOCALE` (Path=/, SameSite=Lax, 1 năm, chỉ `vi`/`en`). Màn đăng nhập chưa có bộ chọn. Lint chặn chuỗi cứng trong JSX và trong `aria-label`, `placeholder`, `alt`, `title`.
- AC-3: BFF chỉ chuyển tiếp trực tiếp `GET /bff/api/v1/me`. Các thao tác đăng nhập, làm mới và đăng xuất dùng POST cùng origin dưới `/bff/auth`. Token chỉ nằm trong cookie httpOnly `eu_access` (Path=/) và `eu_refresh` (Path=/bff/auth).
  - Lỗi yêu cầu do BFF trả dùng `INVALID_REQUEST`, phiên hết hạn dùng `UNAUTHENTICATED`. Không gọi được backend thì trả 502 với `INTERNAL_ERROR`.
- AC-4: manifest (chuỗi lấy từ `messages/vi.json`, luôn là tiếng Việt vì manifest không đổi theo cookie), icon (sinh bằng `pnpm --dir apps/web icons`) và `public/sw.js`.
  - Service worker chỉ cache `/_next/static/` và `/icons/`. Không cache `/bff`, trang HTML hay request khác origin.
  - Trang `/mic-check` cho ghi thử tối đa 15 giây bằng `audio/webm;codecs=opus`. Hỗ trợ được nhận biết bằng `MediaRecorder.isTypeSupported`.
  - Bản ghi chỉ nằm trong blob URL, không upload, không log. Rời trang thì dừng ghi, tắt micro và thu hồi blob URL.

## Cấu hình

| Biến | Mặc định | Ý nghĩa |
|---|---|---|
| `API_URL` | `http://localhost:8080` | Backend mà BFF gọi. Chỉ đọc ở server |
| `APP_ORIGIN` | origin của request | Origin hợp lệ cho request thay đổi dữ liệu, dùng khi chạy sau reverse proxy |

## Thử trên Android thật (checklist qua USB)

Micro và service worker chỉ chạy trên HTTPS hoặc `localhost`. Vì vậy điện thoại phải gọi `localhost` của máy dev qua USB, không mở bằng IP LAN. Ghi kết quả từng mục (đạt / lỗi + ảnh chụp) vào PR. Trước khi có kết quả, PR ghi các mục này là "chưa kiểm chứng".

**Chuẩn bị**
- [ ] Trên điện thoại: bật Developer options và USB debugging, cắm cáp, chấp nhận hộp thoại "Allow USB debugging".
- [ ] Trên máy dev, chạy bản production (service worker chỉ đăng ký ở production). Chọn một trong hai backend:
  - Stub, không cần `.env`, tài khoản `an@example.com` / `mat-khau-dung`. Cần hai terminal, chạy từ root:
    1. Terminal 1: `node apps/web/e2e/stub-backend.mjs` (cổng 18765, để chạy).
    2. Terminal 2: `mise exec -- pnpm --dir apps/web build`
    3. Vẫn ở terminal 2: `API_URL=http://127.0.0.1:18765 mise exec -- pnpm --dir apps/web start` (cổng 3000).
  - Backend thật: chạy theo hướng dẫn của [EUALC-24](EUALC-24.md), rồi `mise exec -- pnpm --dir apps/web build && mise exec -- pnpm --dir apps/web start`.
- [ ] Mở `chrome://inspect/#devices` trên Chrome desktop, thấy tên điện thoại. **Port forwarding…** → thêm `3000` → `localhost:3000`, bật **Enable port forwarding**. Có thể dùng `adb reverse tcp:3000 tcp:3000` thay cho bước này.

**Cài PWA và mở từ màn hình chính**
- [ ] Chrome Android mở `http://localhost:3000`, được chuyển tới trang Đăng nhập.
- [ ] Menu ⋮ có **Cài đặt ứng dụng** (hoặc **Thêm vào màn hình chính**). Cài xong, màn hình chính có icon micro, tên "English Unlocked".
- [ ] Mở từ icon: app chạy standalone (không có thanh địa chỉ), màu thanh trạng thái khớp theme.
- [ ] `chrome://inspect` → **inspect** tab của app → Application → Service Workers: `/sw.js` đang chạy. Cache Storage chỉ có `eu-static-v1` chứa `/_next/static/` và `/icons/`, không có `/bff` hay trang HTML.

**Đăng nhập (trong PWA đã cài)**
- [ ] Đăng nhập đúng: vào Trang chủ, thanh tab 5 mục.
- [ ] Sai mật khẩu: thấy "Email hoặc mật khẩu chưa đúng…", vẫn ở trang Đăng nhập.
- [ ] DevTools → Application → Cookies: `eu_access` có HttpOnly.

**Micro: cấp quyền, ghi và nghe lại.** Làm trong PWA, rồi lặp lại trong tab Chrome, vì đường bật lại quyền ở hai nơi khác nhau.
- [ ] **Thử micro** → **Cho phép micro** → hộp thoại quyền của Android → Cho phép.
- [ ] **Bắt đầu ghi**: đồng hồ chạy; biểu tượng micro xanh của Android hiện. Đọc "Hello, my name is …".
- [ ] **Dừng** → **Nghe lại** phát được giọng mình. Ghi tiếp tới `0:15` thì tự dừng và thấy "Đã ghi đủ 15 giây…".
- [ ] Rời trang khi đang ghi: biểu tượng micro của Android tắt trong vài giây.
- [ ] Nếu có tai nghe Bluetooth: ngắt tai nghe khi đang ghi. Đồng hồ phải dừng, không báo "Đã ghi đủ 15 giây"; chạm **Ghi lại** thì ghi được hoặc thấy "Chưa ghi được" kèm **Thử lại**. Ghi lại màn hình thực tế.

**Từ chối quyền**
- [ ] Xóa quyền micro: giữ icon → Thông tin ứng dụng → Quyền; nếu không có, dùng Chrome → Cài đặt → Cài đặt trang web → Micro → `localhost:3000`. Mở lại app, chọn **Không cho phép**: thấy "Micro đang tắt" và hướng dẫn bật lại.
- [ ] Bật lại quyền theo hướng dẫn rồi chạm **Thử lại**: sẵn sàng ghi. Ghi lại các bước bật quyền thực tế để duyệt microcopy.

**Micro bận**
- [ ] Mở ứng dụng khác đang giữ micro (cuộc gọi thoại, hoặc app ghi âm đang ghi), rồi chạm **Cho phép micro** hoặc **Thử lại**: thấy "Chưa dùng được micro" và "Có thể ứng dụng khác đang dùng…", không thấy "Micro đang tắt".
- [ ] Đóng ứng dụng kia, chạm **Thử lại**: sẵn sàng ghi. Nếu Android cho hai app dùng chung micro nên không tái hiện được, ghi "không tái hiện được" kèm tên app và phiên bản Android.

## Kiểm thử

- Từ root: `mise exec -- pnpm --dir apps/web test` (Vitest), `lint`, `exec tsc --noEmit`, `build`.
- Contrast token (chữ ≥ 4.5:1, focus ring ≥ 3:1, viền ô nhập `input-border` ≥ 3:1 trên `surface` và `background`) và việc `tokens.css` khớp `tokens.json` đều được kiểm tự động. Màu vẫn cần xem lại bằng mắt.
- Chưa kiểm tự động được: ghi âm thật (Chromium headless trên macOS không cấp micro), cài PWA, và bật lại quyền trên Android. Các phần này kiểm thủ công theo mục trên.
- Microcopy màn thử micro lấy từ đánh giá của english-teacher. Người dạy cần rà theo góc nhìn người học A0.
