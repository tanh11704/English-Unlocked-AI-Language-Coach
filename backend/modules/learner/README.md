# Learner · EUALC-26

[Hồ sơ học tập](../../../docs/specs/EUALC-26.md) dùng [OpenAPI](../../../api/API_SPEC.yaml).
`LearnerController` lấy UUID từ JWT. `ProfileService` gọi `IdentityQueries.isActive` trước khi truy cập dữ liệu.
Tài khoản không tồn tại hoặc không hoạt động nhận 401. Không có FK tới identity.

- GET trả 204 khi chưa lưu. Khi đã lưu, hai truy vấn hồ sơ và mục tiêu dùng chung snapshot PostgreSQL.
- PUT thay thế hồ sơ và tập mục tiêu trong một transaction. Upsert khóa dòng theo người dùng trước khi thay mục tiêu. Bỏ qua trường nghề hoặc công nghệ khi PUT sẽ xóa giá trị cũ.
- Mã mục tiêu không phụ thuộc ngôn ngữ giao diện. Không suy ra trình độ hoặc tạo lịch học từ hồ sơ.

Từ root, chạy `mise exec -- ./gradlew :modules:learner:test :app:test --tests '*LearnerProfileIT'`.
Flyway và jOOQ dùng PostgreSQL qua Testcontainers. Nếu Docker CLI dùng OrbStack và Testcontainers không thấy socket, đặt biến cho shell chạy test.

```sh
export DOCKER_HOST="$(docker context inspect --format '{{.Endpoints.docker.Host}}')"
export TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE=/var/run/docker.sock
```
