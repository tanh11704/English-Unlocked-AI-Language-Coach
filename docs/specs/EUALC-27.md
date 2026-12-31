# EUALC-27 · Chủ đề quan tâm

[Jira AC1](https://tanh11704.atlassian.net/browse/EUALC-27) và [SRS FR-USR-11](https://tanh11704.atlassian.net/wiki/spaces/ENGLISH/pages/66122) khác nhau ở chữ “hoặc” và “+”. Người dùng duyệt phương án A theo Jira. Chấp nhận ít nhất ba tag khác nhau hoặc một chủ đề tự nhập sau khi bỏ khoảng trắng hai đầu. Cho phép kết hợp cả hai.

## Thiết kế dữ liệu

Theo [Database Design](https://tanh11704.atlassian.net/wiki/spaces/ENGLISH/pages/131106), bảng learner.learner_interest có khóa chính (user_id uuid, tag text) và custom_text text tùy chọn. Mỗi tag có một dòng. Dành mã nội bộ custom cho dòng chứa chủ đề tự nhập. Không có FK xuyên schema. Khóa giao dịch theo tài khoản khi thay thế toàn bộ danh sách.

## Hợp đồng và UX

[OpenAPI](../../api/API_SPEC.yaml) dùng GET và PUT /api/v1/me/interests theo JWT. GET trả 204 nếu chưa lưu. PUT nhận tags và customText tùy chọn bên cạnh danh sách tag bắt buộc. Dữ liệu sai trả 400 INVALID_REQUEST. Không ghi chủ đề vào log.
Cá nhân cho phép sửa lựa chọn. Luyện AI hiển thị lại chủ đề trong gợi ý Flex Talk. Xếp hạng theo lịch sử thuộc EUALC-98. Không gửi dữ liệu tới AI.

## Bằng chứng AC1

Chạy `mise exec -- ./gradlew :app:test --tests '*LearnerInterestsIT'` với PostgreSQL Testcontainers.

| Test | Red | Green |
|---|---|---|
| ac1PersistsThreeTags | PUT 404 | PUT 200, GET trả đủ ba tag |
| ac1PersistsCustomTopicWithoutTags | PUT 404 | PUT 200, GET trả “Nuôi mèo” và tags rỗng |
| ac1RejectsTwoTagsWithoutCustomTopic | PUT 404 | 400 INVALID_REQUEST khi chỉ nhập khoảng trắng |

Kiểm tra bổ sung gồm từ chối truy cập ẩn danh, tách hai tài khoản, không đếm tag trùng và giữ dữ liệu đã lưu khi cập nhật bị từ chối. Refactor chỉ chỉnh định dạng Kotlin theo ktlint.

Theo english-teacher, người học cần nhận ra chủ đề mình đã chọn. Kiểm tra thủ công với người học A0–A1 xem họ có hiểu hai cách nhập và nhận ra chủ đề tiếng Việt có dấu khi mở Luyện AI. Chưa đánh giá trực tiếp với người học. Việc chọn chủ đề không chứng minh năng lực nói.
