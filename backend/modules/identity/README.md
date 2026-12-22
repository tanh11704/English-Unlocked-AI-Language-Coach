# Identity · module mẫu

Identity quản lý tài khoản. Module khác chỉ dùng `IdentityQueries.userExists(UUID)`. Không trả UserAccount ra khỏi biên module.

Đọc theo luồng trong [package identity](src/main/kotlin/com/englishunlocked/identity) như sau.

1. presentation/UserController chuyển request vào port in RegisterUserUseCase hoặc GetUserUseCase.
2. application/RegisterUserService mở transaction, tạo Email, kiểm tra trùng, gọi UserAccount.register với thời gian từ Clock rồi lưu qua port out UserRepository.
3. domain/Email và UserAccount giữ bất biến. infrastructure/persistence/JooqUserRepository lưu vào `identity.app_user`; unique constraint trên email chặn ghi trùng đồng thời.
4. application/IdentityQueriesService hiện thực api/IdentityQueries cho truy vấn liên module.

Từ root chạy `mise exec -- ./gradlew :modules:identity:test :app:test`. Xem [test mẫu](src/test/kotlin/com/englishunlocked/identity) cho Email và RegisterUserService. Khi nhân bản cấu trúc, đăng ký project trong settings.gradle.kts, nối vào app và kiểm tra ModuleBoundaryTest. Không sao chép logic tài khoản sang module mới.

GetUserService tìm theo UserId. Hiện chưa phát domain event, khi cần sẽ bổ sung cùng outbox.

`/api/v1/users` đã deprecated và phải gỡ trước lần deploy đầu tiên. GET `/users/{id}` cần JWT, chỉ trả khi id trùng `sub`; id khác trả 404 giống hệt id không tồn tại. POST `/users` chỉ có ở profile local/test. Client mới dùng `GET /api/v1/me`.

## Đăng ký email và đăng nhập (EUALC-24)

Luồng: `POST /auth/registrations` → thư chứa mã 6 số → `POST /auth/registrations/{id}/verification` → cặp token. `POST /auth/login` cho tài khoản đã xác thực. Xem [spec](../../../docs/specs/EUALC-24.md).

- **Chống dò email.** Email đã có tài khoản vẫn tạo `pending_registration` với `is_decoy = true`: cùng dạng id (UUIDv7), cùng phản hồi, cùng đếm lượt sai và giới hạn gửi lại, nhưng không bao giờ xác thực được. Thư gửi tới chủ email là "đã có tài khoản", không có mã.
- **Mã.** `code_hash = HMAC-SHA256(app.auth.code-hmac-key, registrationId:mã)`, so sánh constant-time. Hạn 15 phút, tối đa 5 lần sai (UPDATE nguyên tử). Gửi lại giữ registrationId, thay mã, đặt lại lượt và hạn.
- **Giới hạn thư theo email** (`EmailSendPolicy`): 1 thư/60 giây, 5/giờ, 10/ngày, tính chung mọi registrationId. Kiểm tra rồi ghi chạy sau `pg_advisory_xact_lock` theo email. Register vượt giới hạn vẫn trả 202 giống hệt, kèm `resendAfterSeconds`.
- **Không ghi đè tài khoản.** Verify chỉ tạo `app_user` mới hoặc hoàn tất tài khoản `email_verified = false`; cùng transaction hủy các pending khác của email.
- **Mật khẩu.** NFC, 8–128 code point, Argon2id. Hash trước khi mở transaction để không giữ kết nối DB.
- **Đăng nhập chưa xác thực.** Đúng mật khẩu của một trong 3 pending mới nhất → 403 kèm `registrationId`; còn lại 401. Email không tồn tại hoặc tài khoản không ACTIVE vẫn chạy hash giả và trả 401 như sai mật khẩu.
- **Phiên.** Access token JWT HS256 15 phút (`sub` = userId, `sid` = family). Refresh token 256 bit ngẫu nhiên, chỉ lưu SHA-256. Xoay vòng và đăng xuất thuộc AC3 (chưa có).
- **Thư** gửi bất đồng bộ sau commit (`AfterCommitRegistrationMailOutbox`). Lỗi gửi chỉ log loại lỗi và registrationId, không làm hỏng đăng ký.

### Cấu hình

| Biến | Ý nghĩa |
|---|---|
| `AUTH_JWT_SECRET`, `AUTH_CODE_HMAC_KEY` | ≥ 256 bit, khác nhau. Ngoài local/test, thiếu hoặc dùng giá trị dev/test thì app không khởi động. |
| `SPRING_MAIL_HOST` (+ `SPRING_MAIL_PORT`, `SPRING_MAIL_USERNAME`, `SPRING_MAIL_PASSWORD`) | Bắt buộc ở prod. Profile khác thiếu thì chỉ cảnh báo, không gửi thư. Local dùng Mailpit (`http://127.0.0.1:8025`). |

Profile prod/dev thiếu DataSource cũng dừng khi khởi động (`AuthStartupCheck`).

### jOOQ

Code jOOQ sinh vào `build/generated/jooq` bởi task `:modules:identity:generateJooq`: Postgres Testcontainers → Flyway migrate thư mục `backend/app/src/main/resources/db/migration` → `GenerationTool`. Task chỉ chạy lại khi migration đổi (input) và cần Docker. Package sinh ra chỉ được dùng trong `identity.infrastructure` (ArchUnit R2).

## Lỗi HTTP

Client đọc `errorCode` trong `application/problem+json` theo [OpenAPI](../../../api/API_SPEC.yaml).
Email trùng trả 409 với `IDENTITY_EMAIL_ALREADY_USED`. Người dùng không tồn tại trả 404 với `IDENTITY_USER_NOT_FOUND`.
Xác thực: `IDENTITY_REGISTRATION_NOT_FOUND` (404), `IDENTITY_VERIFICATION_CODE_INVALID|EXHAUSTED|EXPIRED` (400, kèm `remainingAttempts`), `IDENTITY_RESEND_TOO_SOON` (429, kèm `Retry-After`), `IDENTITY_INVALID_CREDENTIALS` (401), `IDENTITY_EMAIL_NOT_VERIFIED` (403, kèm `registrationId`), `UNAUTHENTICATED` (401, thiếu hoặc sai JWT).
Request không hợp lệ trả 400 với `INVALID_REQUEST`. Lỗi ngoài dự kiến trả 500 với `INTERNAL_ERROR`.
Không đưa email, ID hay chi tiết exception nội bộ vào thông báo lỗi.
