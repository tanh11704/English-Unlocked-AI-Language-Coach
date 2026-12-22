# EUALC-24 · Đăng ký email, đăng nhập, phiên (PR 1/3: AC1)

[Story](https://tanh11704.atlassian.net/browse/EUALC-24) thuộc Identity & Onboarding. Thứ tự PR: AC1 → AC3 → AC2.
Xem [module Identity](../../backend/modules/identity/README.md), [platform](../../backend/platform/README.md), [OpenAPI](../../api/API_SPEC.yaml) và DATABASE DESIGN §2.1a, §4 trên Confluence ENGLISH.

## Phạm vi PR này

- AC1: đăng ký email bằng mã 6 số nhập trong app; JWT chỉ cấp sau khi xác thực; đăng nhập bằng mật khẩu; `GET /api/v1/me`.
- **Chưa có AC3** (xoay vòng refresh token, đăng xuất, đăng xuất mọi thiết bị) và **chưa có AC2** (Google/Apple). Vì vậy phiên đăng nhập kết thúc khi access token hết hạn sau 15 phút; refresh token đã được cấp và lưu hash nhưng chưa có endpoint đổi.
- `/api/v1/users` cũ deprecated: GET chỉ cho chủ tài khoản, POST chỉ ở local/test. Ticket follow-up gỡ hẳn trước lần deploy đầu tiên.
- Ngoài phạm vi, ticket riêng trước khi deploy: rate limit đăng nhập (SEC-05), chặn mật khẩu phổ biến, job dọn `pending_registration`/`email_send_log`/`refresh_token` theo retention.

## Tham số đã chốt

| Tham số | Giá trị |
|---|---|
| Mã xác thực | 6 số, 15 phút, tối đa 5 lần sai, gửi lại sau 60 giây |
| Giới hạn thư theo email | 1/60 giây, 5/giờ, 10/ngày |
| Mật khẩu | NFC, 8–128 code point, Argon2id |
| Access token | JWT HS256, 15 phút, secret ≥ 256 bit |
| Refresh token | 256 bit ngẫu nhiên, lưu SHA-256, hạn trượt 30 ngày (xoay vòng ở AC3) |

## Kiểm thử

- Domain/application: unit test cho Password, RegistrationId (UUIDv7), VerificationCode, PendingRegistration, EmailSendPolicy, các service.
- Repository/migration: Testcontainers (`Jooq*IT`, `IdentityMigrationIT` chạy toàn bộ migration từ DB rỗng), gồm 20 lần đoán song song, 2 verify song song, 8 transaction song song.
- App: `RegistrationEnumerationIT` (id thật và giả phản hồi giống hệt), `MeSecurityIT`, `LegacyUsersAccessIT`, `LegacyUsersProdProfileIT`, các test khởi động prod (secret, DataSource, `SPRING_MAIL_HOST`).
- Kiểm chứng bằng mutation (sửa tạm rồi hoàn tác): bỏ lưu decoy, đọc-rồi-ghi `failed_attempts`, bỏ advisory lock đều làm test tương ứng đỏ.
- Nội dung thư cần người dạy/PO rà thủ công theo tiêu chí trong kế hoạch.

Chạy từ root: `mise exec -- ./gradlew build` (cần Docker cho Testcontainers và `generateJooq`). Local: `docker compose -f infra/docker-compose.yml up -d` (có Mailpit) rồi `SPRING_PROFILES_ACTIVE=local mise exec -- ./gradlew :app:bootRun`.
