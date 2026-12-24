# ADR-003 · PostgreSQL 16 + pgvector

- Trạng thái: Đã chấp nhận, chưa có bảng dùng vector
- Cập nhật: 28/11/2026

## Bối cảnh
Hệ thống cần dữ liệu quan hệ cho tiến độ học và tìm kiếm vector cho AI memory, topic. Vận hành thêm một vector database là quá nhiều cho một lập trình viên.

## Quyết định
Dùng PostgreSQL 16 với extension pgvector cho cả hai loại dữ liệu. Mỗi module có schema riêng, không có foreign key xuyên schema. Schema thay đổi qua Flyway.

## Hệ quả
- Chỉ cần sao lưu và giám sát một database.
- Dữ liệu và embedding có thể ghi trong cùng transaction.
- Tính toàn vẹn giữa các module do ứng dụng đảm bảo, vì không có foreign key xuyên schema.
- Extension `vector` hiện chỉ được tạo bởi script của Docker Compose local. Migration đầu tiên dùng vector phải tự tạo extension.
- Cần đánh giá lại nếu tải vector ảnh hưởng truy vấn nghiệp vụ.
