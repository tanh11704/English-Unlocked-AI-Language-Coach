# ADR-002 · Kotlin 2, Spring Boot 4, JVM 21

- Trạng thái: Đã chấp nhận, thay lựa chọn Java 21 + Spring Boot 3
- Cập nhật: 24/12/2026

## Bối cảnh
Bản đầu chọn Java 21 vì tận dụng kỹ năng sẵn có. Domain của dự án có nhiều trạng thái hữu hạn và giá trị bất biến, còn backend cần stream SSE và gọi AI song song.

Kế hoạch ngày 20/12/2026 ghi Spring Boot 3.x. Khi dựng dự án, code đã dùng Spring Boot 4 và [AGENTS.md](../../AGENTS.md) §2 cũng quy định bản 4.

## Quyết định
Backend dùng Kotlin 2.x và Spring Boot 4.x trên JVM 21.

## Hệ quả
- Null-safety, `data class`, `value class` và `sealed interface` giúp domain chặt chẽ hơn.
- Vẫn dùng được thư viện Java. Spring cần plugin `kotlin-spring` để proxy class Kotlin.
- Thư viện mới phải tương thích Spring Boot 4. Ví dụ, generator OpenAPI đang bật `useSpringBoot4`.
- Tài liệu cũ còn ghi Java hoặc Spring Boot 3 cần được sửa theo ADR này.
