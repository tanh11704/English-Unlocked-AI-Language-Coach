# ADR-001 · Modular monolith

- Trạng thái: Đã chấp nhận
- Cập nhật: 28/11/2026

## Bối cảnh
Dự án có một lập trình viên. Các miền nghiệp vụ (từ vựng, SRS, hội thoại, phỏng vấn…) cần ranh giới rõ, nhưng nhiều service riêng sẽ tốn chi phí vận hành và làm transaction phức tạp.

## Quyết định
Backend là một ứng dụng Spring Boot chia thành module. Mỗi module sở hữu một schema trong cùng database. Module khác chỉ được gọi `api` công khai hoặc nhận event, không đọc bảng hay lớp nội bộ.

## Hệ quả
- Chỉ build và deploy một ứng dụng, transaction trong module đơn giản.
- Có thể tách một module thành service khi có nhu cầu đo được.
- Lỗi hoặc quá tải ở một module có thể ảnh hưởng cả ứng dụng.
- Ranh giới phải được kiểm tra tự động, xem [ADR-013](ADR-013-architecture-tests.md).
