# Next.js
Từ root dùng `mise exec -- pnpm --dir apps/web gen:api` trước build. Thay gen:api bằng build, lint hoặc exec tsc --noEmit để kiểm tra. Chưa có script test. Chạy dev, thử trên mobile và desktop cả loading, lỗi, retry và thành công. Ghi lại bước tái hiện, không tính typecheck là unit test.

Xem src/app/page.tsx, src/app/globals.css và src/api/client.ts. Giữ Server Component mặc định, chỉ dùng client cho tương tác. Không sửa schema.d.ts. Đọc UI/UX, Learning Methodology trên ENGLISH và ../../.claude/skills/learning-ux/SKILL.md. Dùng token CSS, focus rõ và điều khiển được bằng bàn phím.
