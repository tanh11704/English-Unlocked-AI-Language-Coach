# ADR-014 · jOOQ + Spring Data JDBC, không JPA

- Trạng thái: Đã chấp nhận
- Cập nhật: 20/12/2026

## Bối cảnh
Dashboard và hàng đợi ôn tập cần truy vấn SQL phức tạp. JPA có lazy loading và trạng thái ngầm, dễ rò rỉ vào domain và khó đoán khi đọc code.

## Quyết định
- jOOQ bản open source cho truy vấn và read model. Bản này miễn phí với PostgreSQL.
- Spring Data JDBC cho aggregate đơn giản.
- Không dùng JPA/Hibernate.
- Code jOOQ được sinh trong lúc build từ schema sau khi chạy Flyway.

## Hệ quả
- Truy vấn được kiểm tra kiểu theo schema thật. Đổi cột làm code sai không compile.
- Build cần Docker khi phải sinh lại code, vì task chạy PostgreSQL bằng Testcontainers.
- Mapping giữa bản ghi và domain phải viết rõ trong `infrastructure`.
- Code jOOQ của một module chỉ được dùng trong `infrastructure` của module đó (luật R2).
- Hiện module `identity` chỉ dùng jOOQ. Spring Data JDBC được thêm khi có aggregate phù hợp.
