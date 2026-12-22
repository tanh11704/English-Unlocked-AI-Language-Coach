# Next.js
Từ root, chạy `mise exec -- pnpm --dir apps/web gen:api` trước build. Kiểm tra bằng các script `test` (Vitest), `lint`, `exec tsc --noEmit` và `build`. Script `test:e2e` (Playwright) build bản production rồi chạy với stub backend trong e2e/. Lần đầu cần `exec playwright install chromium`. Typecheck không thay cho unit test. Chạy dev, thử trên mobile và desktop cả loading, lỗi, retry và thành công. Ghi lại bước tái hiện.

Xem src/app/layout.tsx, src/app/(shell), src/api/client.ts và [spec EUALC-23](../../docs/specs/EUALC-23.md). Giữ Server Component mặc định, chỉ dùng client cho tương tác. Không sửa schema.d.ts. Đọc UI/UX, Learning Methodology trên ENGLISH và ../../.claude/skills/learning-ux/SKILL.md. Dùng token CSS, focus rõ và điều khiển được bằng bàn phím.

- Chuỗi hiển thị nằm trong messages/vi.json và en.json, hai file có cùng tập key. Lint chặn chuỗi cứng, kể cả trong aria-label, placeholder, alt, title. Nội dung học tiếng Anh nằm trong src/content, không đặt trong messages.
- Màu sửa ở packages/design-tokens/tokens.json, rồi chạy script `tokens` và `icons`. Không sửa tay tokens.css.
- Trình duyệt chỉ gọi BFF /bff cùng origin, không gọi thẳng backend. Endpoint mới phải thêm vào danh sách cho phép trong src/app/bff/[...path]/route.ts kèm test. Token chỉ nằm trong cookie httpOnly. public/sw.js không được cache /bff hay trang HTML.
- Audio ghi thử chỉ nằm trong blob URL, không upload, không log.
