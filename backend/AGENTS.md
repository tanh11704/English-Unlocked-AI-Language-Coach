# Backend
Từ root chạy `make backend-build` (tức `mise exec -- ./gradlew build`), hoặc `mise exec -- ./gradlew :modules:identity:test :app:test` (thay identity theo module). Sau khi sửa controller/DTO, chạy `make gen-openapi` để cập nhật `api/API_SPEC.yaml` (Swagger UI chỉ bật ở `local`/`dev`, tắt ở `prod`). Chỉ format file đã sửa bằng `mise exec -- ktlint -F <file.kt>`, đọc lại file rồi chạy :modules:identity:detekt và ktlintCheck. Kiểm tra diff sau format.

Đọc [module mẫu](modules/identity/README.md), API_SPEC.yaml và spec module trên ENGLISH.
- presentation → application → domain ← infrastructure. api chỉ chứa hợp đồng liên module.
- Domain Kotlin thuần, value class cho ID, bất biến, inject Clock. Transaction ở public use case. Không JPA hay FK xuyên schema.
- JUnit, Kotest assertions và MockK. Kiểm tra cả trường hợp vi phạm biên trong backend/app.
