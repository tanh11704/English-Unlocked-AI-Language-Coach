# EUALC-16 · Common platform

[Story](https://tanh11704.atlassian.net/browse/EUALC-16) thuộc Foundation & Platform.
Xem [quy ước platform](../../backend/platform/README.md) và [module Identity](../../backend/modules/identity/README.md).

- AC1 kiểm tra mã lỗi theo [OpenAPI](../../api/API_SPEC.yaml), status 400, 404, 409, 500 và thông báo an toàn qua MockMvc.
- AC2 kiểm tra Clock UTC, thời điểm cố định và quy tắc ArchUnit cấm gọi trực tiếp Instant.now().
- AC3 kiểm tra masking, console JSON và liên kết trace qua HTTP. Không triển khai collector hay dashboard.

Chạy từ root bằng `mise exec -- ./gradlew build`. Các test migration hiện có cần Docker.
