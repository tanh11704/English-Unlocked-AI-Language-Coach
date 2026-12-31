# Learner · EUALC-26

[Hồ sơ học tập](../../../docs/specs/EUALC-26.md) dùng [OpenAPI](../../../api/API_SPEC.yaml).
`LearnerController` lấy UUID từ JWT. `ProfileService` gọi `IdentityQueries.isActive` trước khi truy cập dữ liệu.
Tài khoản không tồn tại hoặc không hoạt động nhận 401. Không có FK tới identity.

- GET trả 204 khi chưa lưu. Khi đã lưu, hai truy vấn hồ sơ và mục tiêu dùng chung snapshot PostgreSQL.
- PUT thay thế hồ sơ và tập mục tiêu trong một transaction. Upsert khóa dòng theo người dùng trước khi thay mục tiêu. Bỏ qua trường nghề hoặc công nghệ khi PUT sẽ xóa giá trị cũ.
- Mã mục tiêu không phụ thuộc ngôn ngữ giao diện. Không suy ra trình độ hoặc tạo lịch học từ hồ sơ.

## Mục tiêu ghi nhớ · EUALC-32 AC2

- `GET` và `PUT /api/v1/me/review-settings` lưu `learner_profile.desired_retention` (`numeric(3,2)`, mặc định `0.90`, nhận `0.80`–`0.97` theo bước `0.01`; giá trị sai trả `400 INVALID_REQUEST`).
- `ReviewSettingsService` triển khai hợp đồng công khai `learner.api.ReviewSettingsQueries` để `srs` đọc mục tiêu ghi nhớ hiện tại.
- Nếu người học chỉ lưu `review-settings` và chưa có mục tiêu học trong `learner.learning_goal`, `GET /api/v1/me/learner-profile` vẫn trả `204`. Cập nhật hồ sơ không ghi đè `desired_retention` và cập nhật `desired_retention` không làm mất các trường hồ sơ.

Từ root, chạy `mise exec -- ./gradlew :modules:learner:test :modules:learner:jacocoTestReport :app:test --tests '*LearnerProfileIT' --tests '*ReviewSettingsTest'`.
Flyway và jOOQ dùng PostgreSQL qua Testcontainers. Nếu Docker CLI dùng OrbStack và Testcontainers không thấy socket, đặt biến cho shell chạy test.

```sh
export DOCKER_HOST="$(docker context inspect --format '{{.Endpoints.docker.Host}}')"
export TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE=/var/run/docker.sock
```

## Chủ đề quan tâm · EUALC-27

[Thiết kế và AC1](../../../docs/specs/EUALC-27.md) dùng GET và PUT `/api/v1/me/interests`. Chủ JWT chọn từ ba tag khác nhau hoặc nhập một chủ đề riêng. Danh sách mã được hỗ trợ gồm `tech`, `travel`, `football`, `food`, `music`. `custom` chỉ dùng nội bộ trong bảng `learner.learner_interest`. Dữ liệu độc lập với hồ sơ và cài đặt ôn tập. Flex Talk hiển thị lại những lựa chọn đã lưu.

Chạy `mise exec -- ./gradlew :modules:learner:check :app:test --tests '*LearnerInterestsIT'` để kiểm tra quy tắc, hợp đồng và lưu trữ.

## Phong cách hướng dẫn · EUALC-28

[Thiết kế PER-01/02](../../../docs/specs/EUALC-28.md) mở rộng hồ sơ bằng
`personalityId` và `roastLevel`. Client cũ có thể bỏ qua cả hai trường khi PUT.
Mã ngoài danh sách hoặc mức ngoài 0–3 trả `400 INVALID_REQUEST`.
Web và iOS hiển thị lựa chọn trong Hồ sơ học tập và lưu cùng các mục tiêu.

Theo [EUALC-29](../../../docs/specs/EUALC-29.md), web và iOS hiển thị ví dụ sửa lỗi
ngay khi chọn phong cách hoặc mức đùa. Thay đổi bản xem trước không ghi hồ sơ.

`ProfileService` triển khai hợp đồng công khai `learner.api.CoachingPreferencesQueries`
để `:app` lấy phong cách và mức đùa đã lưu cho lượt trò chuyện kế tiếp. Kết quả là `null` khi
chưa có mục tiêu học, kể cả khi đã lưu `review-settings`. Tài khoản không hoạt động
bị từ chối với `UNAUTHENTICATED`.
