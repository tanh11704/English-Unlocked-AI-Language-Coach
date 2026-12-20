---
paths:
  - "backend/modules/*/src/main/kotlin/**/infrastructure/persistence/**"
  - "backend/**/db/migration/**/*.sql"
---
# Persistence & migration

- jOOQ cho truy vấn và read model; Spring Data JDBC cho aggregate đơn giản. Không JPA/Hibernate.
- Code jOOQ được sinh từ schema sau Flyway; không sửa tay code sinh ra.
- Migration: chỉ thêm file mới `db/migration/<schema>/V<n>__<mo_ta>.sql`, không sửa file đã có.
- Mỗi module chỉ ghi vào schema của mình. Không foreign key xuyên schema.
- Khóa chính UUIDv7; cột thời gian `timestamptz` (UTC).
- Output AI có cấu trúc lưu `jsonb` kèm `prompt_version`, `schema_version`.
- Tránh N+1: lấy dữ liệu bằng một truy vấn có join/projection.
- Integration test dùng Testcontainers Postgres 16 + pgvector, không dùng H2.
- Event handler idempotent qua bảng `processed_event(event_id, handler)`.
