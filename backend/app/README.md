# Database của app

Spring Boot chạy [Flyway V1](src/main/resources/db/migration/V1__baseline.sql) khi khởi động với PostgreSQL 16.
Tài khoản migration cần quyền tạo schema và cài extension citext nếu chưa có.
Xem [thiết kế EUALC-15](../../docs/specs/EUALC-15.md).
Các thay đổi tiếp theo dùng file mới theo mẫu `V<yyyymmddHHmm>__<desc>.sql`.

Các cột timestamptz lưu thời điểm tuyệt đối. Múi giờ phiên PostgreSQL quyết định cách hiển thị.
Module identity vẫn dùng InMemoryUserRepository nên dữ liệu đăng ký qua API chưa được ghi vào app_user.

Từ thư mục gốc, bật Docker và chạy kiểm thử trên database tạm riêng cho từng test.

```sh
mise exec -- ./gradlew :app:test --tests '*FlywayMigrationTest'
```
