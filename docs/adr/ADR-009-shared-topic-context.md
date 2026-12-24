# ADR-009 · Topic Context dùng chung

- Trạng thái: Đã chấp nhận, chưa hiện thực
- Cập nhật: 28/11/2026

## Bối cảnh
Flex Talk (FLX), Shadowing (SHD) và luyện từ vựng (VPR) đều cần hiểu chủ đề người học chọn. Nếu mỗi tính năng tự phân tích, chi phí AI tăng và kết quả có thể không nhất quán.

## Quyết định
Module `topic` phân tích chủ đề một lần, tạo Topic Context và cache theo hash của nội dung. Ba tính năng dùng lại kết quả qua `api` của module này.

## Hệ quả
- Giảm số lần gọi AI và giữ từ vựng, ngữ cảnh nhất quán giữa các tính năng.
- Đổi prompt hoặc schema phân tích phải làm mới cache.
- Chủ đề là dữ liệu không tin cậy, nên phải kiểm duyệt và bọc trong `<user_content>`.
- Thay đổi Topic Context có thể ảnh hưởng cả ba tính năng.
