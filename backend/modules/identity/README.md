# Identity · module mẫu

Identity quản lý tài khoản. Module khác dùng API công khai `IdentityQueries.userExists(UUID)` hoặc `IdentityQueries.isActive(UUID)` khi cần xác nhận tài khoản đang hoạt động. Không trả UserAccount ra khỏi biên module.

Đọc theo luồng trong [package identity](src/main/kotlin/com/englishunlocked/identity) như sau.

1. presentation/UserController chuyển request vào port in RegisterUserUseCase hoặc GetUserUseCase.
2. application/RegisterUserService mở transaction, tạo Email, kiểm tra trùng, gọi UserAccount.register với thời gian từ Clock rồi lưu qua port out UserRepository.
3. domain/Email và UserAccount giữ bất biến. infrastructure/persistence/JooqUserRepository lưu vào `identity.app_user`; unique constraint trên email chặn ghi trùng đồng thời.
4. application/IdentityQueriesService hiện thực api/IdentityQueries cho truy vấn liên module.

Từ root chạy `mise exec -- ./gradlew :modules:identity:test :app:test`. Xem [test mẫu](src/test/kotlin/com/englishunlocked/identity) cho Email và RegisterUserService. Khi nhân bản cấu trúc, đăng ký project trong settings.gradle.kts, nối vào app và kiểm tra ModuleBoundaryTest. Không sao chép logic tài khoản sang module mới.

GetUserService tìm theo UserId. Hiện chưa phát domain event, khi cần sẽ bổ sung cùng outbox.

`/api/v1/users` đã deprecated và phải gỡ trước lần deploy đầu tiên. GET `/users/{id}` cần JWT, chỉ trả khi id trùng `sub` (so theo giá trị UUID); id khác trả 404 giống hệt id không tồn tại. POST `/users` chỉ mở khi mọi profile đang bật thuộc {local, test} (cùng quy tắc `AuthSecrets.isLocalOrTestOnly`). Client mới dùng `GET /api/v1/me`.

## Đăng ký email và đăng nhập (EUALC-24)

Luồng: `POST /auth/registrations` → thư chứa mã 6 số → `POST /auth/registrations/{id}/verification` → cặp token. `POST /auth/login` cho tài khoản đã xác thực. Xem [spec](../../../docs/specs/EUALC-24.md).

- **Chống dò email.** Email đã có tài khoản vẫn tạo `pending_registration` với `is_decoy = true`: cùng dạng id (UUIDv7), cùng phản hồi, cùng đếm lượt sai và giới hạn gửi lại, nhưng không bao giờ xác thực được. Thư gửi tới chủ email là "đã có tài khoản", không có mã.
- **Mã.** `code_hash = HMAC-SHA256(app.auth.code-hmac-key, registrationId:mã)`, so sánh constant-time. Hạn 15 phút, tối đa 5 lần sai (UPDATE nguyên tử). Gửi lại giữ registrationId, thay mã, đặt lại lượt và hạn.
- **Giới hạn thư theo email** (`EmailSendPolicy`): 1 thư/60 giây, 5/giờ, 10/ngày, tính chung mọi registrationId. Kiểm tra rồi ghi chạy sau `pg_advisory_xact_lock` theo email. Register vượt giới hạn vẫn trả 202 giống hệt, kèm `resendAfterSeconds`.
- **Không ghi đè tài khoản.** Verify chỉ tạo `app_user` mới hoặc hoàn tất tài khoản `email_verified = false` (lấy tên hiển thị vừa nhập); cùng transaction hủy các pending khác của email. Email đã xác thực qua đường khác thì hủy mọi pending mở và trả lời như lần đăng ký đã hủy. Lỗi khi tạo/hoàn tất tài khoản rollback cả `consumed_at`.
- **Transaction.** `RegisterWithPasswordService` cần `TransactionOperations`, `VerifyRegistrationService` cần `EmailLock`, không có giá trị mặc định. Chỉ khi app không có DataSource, `NoDatabaseTransactionAutoConfiguration` cấp bản không transaction để context khởi động (prod/dev vẫn bị `AuthStartupCheck` chặn).
- **Mật khẩu.** NFC, 8–128 code point, Argon2id. Hash trước khi mở transaction để không giữ kết nối DB.
- **Đăng nhập.** Chỉ tra `app_user` đã xác thực và ACTIVE, không tra `pending_registration`. Mọi lỗi (sai email, sai mật khẩu, mật khẩu sai độ dài, email chưa xác thực, tài khoản không ACTIVE) trả cùng một 401 `IDENTITY_INVALID_CREDENTIALS`; mọi đường chạy đúng một lần Argon2 (hash giả khi không có tài khoản). Yêu cầu cho client (chưa làm): app lưu `registrationId` sau khi đăng ký để quay lại màn nhập mã; người chưa nhập mã mà đổi máy hoặc cài lại app thì đăng ký lại.
- **Dữ liệu vào.** Mật khẩu sai độ dài → 400 `IDENTITY_PASSWORD_INVALID`; email hoặc tên hiển thị không hợp lệ → 400 `INVALID_REQUEST` (Problem Details chưa có trường ghi tên trường lỗi). Kiểm tra trước khi hash.
- **Phiên.** Access token JWT HS256 15 phút (`sub` = userId, `sid` = family). Refresh token 256 bit ngẫu nhiên, chỉ lưu SHA-256. Dùng `POST /api/v1/auth/refresh` để đổi cặp token, `/api/v1/auth/logout` để thu hồi phiên hoặc `/api/v1/auth/logout-all` để thu hồi mọi phiên của chủ JWT. Xem [EUALC-137](../../../docs/specs/EUALC-137.md).
- **Thư** gửi bất đồng bộ sau commit (`AfterCommitRegistrationMailOutbox`) trên executor riêng `registrationMailExecutor` (2 luồng, hàng đợi 100, đầy thì bỏ thư và ghi log, khi tắt app chờ gửi nốt tối đa 20 giây; không thay `applicationTaskExecutor`). SMTP timeout 5s kết nối, 10s đọc/ghi. Lỗi gửi chỉ log loại lỗi và registrationId, không làm hỏng đăng ký.

### Cấu hình

| Biến | Ý nghĩa |
|---|---|
| `AUTH_JWT_SECRET`, `AUTH_CODE_HMAC_KEY` | ≥ 256 bit, khác nhau, tạo mỗi biến bằng `openssl rand -base64 48`. Chỉ nới lỏng (cho phép giá trị dev/test) khi có ít nhất một profile và mọi profile đang bật thuộc {local, test} (`AuthSecrets.isLocalOrTestOnly`); còn lại thiếu hoặc dùng giá trị dev/test thì app không khởi động. |
| `SPRING_MAIL_HOST` (+ `SPRING_MAIL_PORT`, `SPRING_MAIL_USERNAME`, `SPRING_MAIL_PASSWORD`) | Bắt buộc ở prod. Profile khác thiếu thì chỉ cảnh báo, không gửi thư. Local dùng Mailpit (`http://127.0.0.1:8025`). |

Profile prod/dev thiếu DataSource cũng dừng khi khởi động (`AuthStartupCheck`).

### jOOQ

Code jOOQ sinh vào `build/generated/jooq` bởi task `:modules:identity:generateJooq`: Postgres Testcontainers → Flyway migrate thư mục `backend/app/src/main/resources/db/migration` → `GenerationTool`. Task chỉ chạy lại khi migration đổi (input) và cần Docker. Package sinh ra chỉ được dùng trong `identity.infrastructure` (ArchUnit R2).

## Lỗi HTTP

Client đọc `errorCode` trong `application/problem+json` theo [OpenAPI](../../../api/API_SPEC.yaml).
Email trùng trả 409 với `IDENTITY_EMAIL_ALREADY_USED`. Người dùng không tồn tại trả 404 với `IDENTITY_USER_NOT_FOUND`.
Xác thực: `IDENTITY_REGISTRATION_NOT_FOUND` (404), `IDENTITY_VERIFICATION_CODE_INVALID|EXHAUSTED|EXPIRED` (400, kèm `remainingAttempts`), `IDENTITY_PASSWORD_INVALID` (400), `IDENTITY_RESEND_TOO_SOON` (429, kèm `Retry-After`), `IDENTITY_INVALID_CREDENTIALS` (401, mọi lỗi đăng nhập), `UNAUTHENTICATED` (401, thiếu hoặc sai JWT, hoặc tài khoản không còn ACTIVE).
Thông báo lỗi hiện chỉ có tiếng Việt; client tự hiển thị theo `errorCode`.
Request không hợp lệ trả 400 với `INVALID_REQUEST`. Lỗi ngoài dự kiến trả 500 với `INTERNAL_ERROR`.
Không đưa email, ID hay chi tiết exception nội bộ vào thông báo lỗi.
