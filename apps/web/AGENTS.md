# Next.js
Từ root, chạy `make gen-web` (tức `mise exec -- pnpm --dir apps/web gen:api`, dùng Orval) trước build. Kiểm tra bằng các script `test` (Vitest), `lint`, `exec tsc --noEmit` và `build`. Script `test:e2e` (Playwright) build bản production rồi chạy với stub backend trong e2e/. Lần đầu cần `exec playwright install chromium`. Typecheck không thay cho unit test. Chạy dev, thử trên mobile và desktop cả loading, lỗi, retry và thành công. Ghi lại bước tái hiện.

Xem src/app/layout.tsx, src/app/(shell), src/api/client.ts và [spec EUALC-23](../../docs/specs/EUALC-23.md). Giữ Server Component mặc định, chỉ dùng client cho tương tác. Không sửa code sinh trong `src/api/generated/`. Đọc UI/UX, Learning Methodology trên ENGLISH và ../../.claude/skills/learning-ux/SKILL.md. Dùng token CSS, focus rõ và điều khiển được bằng bàn phím.

- Chuỗi hiển thị nằm trong messages/vi.json và en.json, hai file có cùng tập key. Lint chặn chuỗi cứng, kể cả trong aria-label, placeholder, alt, title. Nội dung học tiếng Anh nằm trong src/content, không đặt trong messages.
- Màu sửa ở packages/design-tokens/tokens.json, rồi chạy script `tokens` và `icons`. Không sửa tay tokens.css.
- Trình duyệt chỉ gọi BFF /bff cùng origin, không gọi thẳng backend. Endpoint đi qua proxy phải có trong danh sách cho phép của `src/app/bff/[...path]/route.ts` kèm test. Giữ route login và logout riêng, kiểm tra Origin trước khi thay đổi phiên. Token chỉ nằm trong cookie httpOnly. public/sw.js không được cache /bff hay trang HTML.
- Audio ghi thử chỉ nằm trong blob URL, không upload, không log.

## Phiên đăng nhập

- Xem [EUALC-138](../../docs/specs/EUALC-138.md). Client sinh bởi Orval dùng `customFetch` trong `src/api/client.ts` cho request cần xác thực. Giữ cơ chế dùng chung một lần refresh và giới hạn một lần gửi lại. Không tự retry 401 ở TanStack Query.
- Refresh và logout chỉ đọc `eu_refresh` từ cookie Path=/bff/auth. Không mở proxy trực tiếp tới `/api/v1/auth/*`. Không chuyển token cho JavaScript. Middleware không đọc được refresh cookie trên trang, nên giữ bước POST cùng origin và kiểm tra `safeNext`.
- Khi đổi luồng phiên, kiểm tra cả cache `["me"]`, Back sau đăng xuất, 401 đồng thời, cookie hết hạn và trường hợp backend không phản hồi. Chạy Vitest và Playwright với stub trong `e2e/`.
