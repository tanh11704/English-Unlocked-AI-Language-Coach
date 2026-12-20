# Module `identity`

Đây là module mẫu: module mới sao chép cấu trúc này (`domain`, `application`, `infrastructure`, `presentation`, `api`).

## Trách nhiệm
Quản lý tài khoản người dùng (`UserAccount`), đăng ký bằng email và truy vấn thông tin người dùng.

## Use cases (port in)
- `RegisterUserUseCase` (`RegisterUserService`): đăng ký user mới theo email và `displayName`.
- `GetUserUseCase` (`GetUserService`): lấy thông tin user theo `UserId`.

## Ports (out)
- `UserRepository`: lưu và tìm kiếm `UserAccount` (hiện dùng `InMemoryUserRepository`, sẽ thay bằng `JooqUserRepository` ở EUALC-15).

## Public API cho module khác (`api/`)
- `IdentityQueries.userExists(id: UUID): Boolean`: kiểm tra user tồn tại mà không làm lộ `UserAccount`.

## Domain events
- Chưa có (sẽ bổ sung cùng outbox khi cần).
