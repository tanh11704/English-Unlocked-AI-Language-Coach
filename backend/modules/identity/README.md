# Identity · module mẫu

Identity quản lý tài khoản. Module khác chỉ dùng `IdentityQueries.userExists(UUID)`. Không trả UserAccount ra khỏi biên module.

Đọc theo luồng trong [package identity](src/main/kotlin/com/englishunlocked/identity) như sau.

1. presentation/UserController chuyển request vào port in RegisterUserUseCase hoặc GetUserUseCase.
2. application/RegisterUserService mở transaction, tạo Email, kiểm tra trùng, gọi UserAccount.register với thời gian từ Clock rồi lưu qua port out UserRepository.
3. domain/Email và UserAccount giữ bất biến. infrastructure/persistence/InMemoryUserRepository là adapter tạm, dữ liệu mất khi khởi động lại. Kiểm tra trùng trong service chưa thay thế được unique constraint khi ghi đồng thời.
4. application/IdentityQueriesService hiện thực api/IdentityQueries cho truy vấn liên module.

Từ root chạy `mise exec -- ./gradlew :modules:identity:test :app:test`. Xem [test mẫu](src/test/kotlin/com/englishunlocked/identity) cho Email và RegisterUserService. Khi nhân bản cấu trúc, đăng ký project trong settings.gradle.kts, nối vào app và kiểm tra ModuleBoundaryTest. Không sao chép logic tài khoản sang module mới.

GetUserService tìm theo UserId. Kế hoạch EUALC-15 thay adapter tạm bằng JooqUserRepository. Hiện chưa phát domain event, khi cần sẽ bổ sung cùng outbox.

## Lỗi HTTP

Client đọc `errorCode` trong `application/problem+json` theo [OpenAPI](../../../api/API_SPEC.yaml).
Email trùng trả 409 với `IDENTITY_EMAIL_ALREADY_USED`. Người dùng không tồn tại trả 404 với `IDENTITY_USER_NOT_FOUND`.
Request không hợp lệ trả 400 với `INVALID_REQUEST`. Lỗi ngoài dự kiến trả 500 với `INTERNAL_ERROR`.
Không đưa email, ID hay chi tiết exception nội bộ vào thông báo lỗi.
