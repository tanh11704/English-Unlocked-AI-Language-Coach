---
name: new-module
disable-model-invocation: true
allowed-tools: Bash(mise exec -- ./gradlew :modules:*:test), Bash(mise exec -- ./gradlew :modules:*:test --tests *), Bash(mise exec -- ./gradlew :app:test), Bash(mise exec -- ./gradlew :modules:*:ktlintCheck), Bash(make gen-openapi), Bash(make gen-web)
description: Tạo module Kotlin theo identity
argument-hint: module-name
---
Xác nhận $ARGUMENTS là tên module chữ thường phân cách bằng dấu gạch ngang, chưa tồn tại và có story đã duyệt. Đọc backend/AGENTS.md và backend/modules/identity/README.md. Xác định schema, port công khai và một use case theo AC.
Áp dụng [TDD](../tdd/SKILL.md) với kế hoạch có english-teacher. Chỉ chuẩn bị project trống đủ chạy test trước Red. Đăng ký :modules:<name> và projectDir trong settings.gradle.kts, dùng eu.module-conventions.
- Red — Viết và chạy test hành vi đầu tiên. Xác nhận lỗi đúng AC rồi chờ duyệt.
- Green — Triển khai phần tối thiểu qua domain, application, adapter và api cần thiết. Nối app và chạy lại cùng test. Nếu module có HTTP controller, gắn annotation SpringDoc (`@Tag`, `@Operation(operationId)`, `@Schema`), chạy `make gen-openapi` và `make gen-web` để đáp ứng ArchUnit C1–C4 và `OpenApiSpecSyncTest`.
- Refactor — Kiểm tra biên module, chạy test module, :app:test và lint. Thêm README, báo diff và AC còn thiếu. Nhắc người dùng thêm vào `allow` trong .claude/settings.json đúng ba lệnh `mise exec -- ./gradlew :modules:<name>:test`, `:modules:<name>:test --tests *` và `:modules:<name>:classes`, không dùng wildcard rộng hơn.
