# ADR-006 · Domain event + transactional outbox

- Trạng thái: Đã chấp nhận, đã có bảng nhưng chưa có luồng phát và nhận event
- Cập nhật: 28/11/2026

## Bối cảnh
Một hành động như kết thúc hội thoại cần kích hoạt nhiều việc ở module khác. Gọi trực tiếp làm các module phụ thuộc nhau và dễ mất việc khi một bước lỗi.

## Quyết định
Module ghi domain event vào `infra.outbox_event` trong cùng transaction với dữ liệu nghiệp vụ. Một tiến trình nền phát event cho các handler trong ứng dụng. Handler dùng `infra.processed_event` để chống xử lý lặp. Chưa dùng message broker.

## Hệ quả
- Event không mất khi transaction đã commit, và handler lỗi có thể chạy lại.
- Event có thể đến nhiều lần, nên mọi handler phải idempotent.
- Dữ liệu ở module nhận cập nhật trễ hơn module phát.
- `AfterCommitRegistrationMailOutbox` của `identity` không phải transactional outbox. Thư được gửi từ bộ nhớ sau commit và có thể mất.
- Cần theo dõi event bị kẹt và dọn event cũ.
