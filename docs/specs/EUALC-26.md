# EUALC-26 · Hồ sơ học tập

[Jira EUALC-26](https://tanh11704.atlassian.net/browse/EUALC-26) · [PRD §2](https://tanh11704.atlassian.net/wiki/spaces/ENGLISH/pages/131129) · [SRS §3.1](https://tanh11704.atlassian.net/wiki/spaces/ENGLISH/pages/66122)

## Hợp đồng

[OpenAPI](../../api/API_SPEC.yaml) quy định GET và PUT tại `/api/v1/me/learner-profile`.
Chủ hồ sơ là người dùng đã xác thực qua JWT. GET trả 204 khi chưa thiết lập. PUT thay thế toàn bộ lựa chọn và trả 200 cùng hồ sơ đã lưu.

| AC | Dữ liệu | Kiểm tra khi mở lại |
|---|---|---|
| 1 | `goals` | Giữ các mục tiêu đã chọn, không suy ra trình độ từ mục tiêu. |
| 2 | `dailyMinutes` | Tổng phút mỗi ngày, chọn 20, 30, 60, 90 hoặc nhập số nguyên từ 5 đến 240. Ngoài khoảng trả 400 `INVALID_REQUEST`. |
| 3 | `profession`, `techStack`, `sourceLanguage`, `targetLanguage`, `locale` | Nghề và công nghệ có thể bỏ qua. Lưu riêng ngôn ngữ nguồn, ngôn ngữ đích và giọng tham chiếu. |

## Quyết định dữ liệu đã duyệt

[Database Design](https://tanh11704.atlassian.net/wiki/spaces/ENGLISH/pages/131106) mô tả FK từ `learner.learner_profile.user_id` tới `identity.app_user`.
Theo quyết định của người dùng cho EUALC-26 và [ADR-003](../adr/ADR-003-postgresql-pgvector.md), giữ `user_id UUID PRIMARY KEY` và bỏ FK xuyên schema.
Module learner kiểm tra tài khoản qua API công khai `IdentityQueries`. Mục tiêu thuộc `learner.learning_goal`.

Ánh xạ `locale` vào `target_locale` (mặc định khi khởi tạo là `en-US`), độc lập với `ui_locale`.
Không ghi nội dung hồ sơ vào log. Không thay đổi placement test, sở thích hay lịch học.

[Test hợp đồng](../../backend/app/src/test/kotlin/com/englishunlocked/auth/LearnerProfileIT.kt) dùng tài khoản kiểm thử riêng và PostgreSQL qua Testcontainers.

## Web và iOS

Mở **Cá nhân → Hồ sơ học tập**. Chọn một hoặc nhiều mục tiêu, chọn số phút hoặc nhập số khác và lưu. Nghề nghiệp nhập tự do, danh sách công nghệ phân cách bằng dấu phẩy. Hồ sơ mới dùng cặp tiếng Việt → tiếng Anh. Giọng tham chiếu mặc định là Anh Mỹ, có thể đổi sang Anh Anh.

Khi tải thất bại, chọn **Thử lại**. Khi lưu thất bại, giữ nguyên lựa chọn trong biểu mẫu để thử lại. Trên Web, [Playwright](../../apps/web/e2e/learner.spec.ts) kiểm tra hai chiều rộng 375 và 1280 px. BFF chỉ chuyển GET và PUT cho đường dẫn hồ sơ hiện tại.

iOS Debug dùng tài khoản giả có sẵn và giữ hồ sơ trong bộ nhớ đến khi đóng tiến trình. Release dùng AuthSession và client OpenAPI. Trên thiết bị, thử VoiceOver, cỡ chữ lớn, mất mạng khi lưu và mở lại sau khi kết nối. Xác nhận đổi giọng không đổi ngôn ngữ giao diện.

## Lưu trữ

- `learner.learner_profile` lưu `user_id`, `daily_minutes` (5–240), `profession` và `tech_stack` tùy chọn, `source_language`, `target_language`, `target_locale`, `created_at` và `updated_at` theo UTC.
- `learner.learning_goal` có khóa chính ghép `(user_id, goal)` và FK nội bộ tới hồ sơ. Khi thay thế hồ sơ, cập nhật cả tập mục tiêu trong cùng transaction. Hai lựa chọn ban đầu trên giao diện là giao tiếp (CONVERSATION) và phỏng vấn (INTERVIEW). Mã khác đã lưu phải được giữ khi sửa thời lượng.

## Bằng chứng TDD

Người dùng đã duyệt kế hoạch, duyệt Red theo nhóm AC1–3 và duyệt bỏ FK xuyên schema.
Chạy cùng lệnh trước và sau khi triển khai với Docker đang hoạt động.

```sh
mise exec -- ./gradlew :app:test --tests '*LearnerProfileIT'
```

| AC | Test | Red tại PUT | Green |
|---|---|---|---|
| 1 | `ac1PersistsMultipleGoals` | 404, cần 200 | 200, GET trả cả hai mục tiêu |
| 2 | `ac2PersistsDailyMinutes` | Mỗi giá trị 20, 30, 60, 90, 25, 5, 240 trả 404, cần 200 | Cả 7 trả 200 và đọc lại đúng |
| 2 | `ac2RejectsOutOfRangeMinutes` | 4 và 241 đều trả 404, cần 400 | Cả hai trả 400 với `INVALID_REQUEST` |
| 3 | `ac3PersistsWorkAndLanguageSettings` | 404, cần 200 | 200, GET trả đúng nghề, công nghệ, vi, en, en-GB |

Sau Green, làm rõ tên bảng trong repository và kiểm tra lại bằng `mise exec -- ./gradlew test`.
Hai test hồi quy bổ sung kiểm tra xác thực, cách ly tài khoản, xóa lựa chọn cũ và giữ hồ sơ khi cập nhật lỗi.
Các kiểm tra này dùng PostgreSQL qua Testcontainers.

**Đánh giá sư phạm.** Theo nhận xét của english-teacher, hồ sơ giúp người học kiểm tra lại mục tiêu và quỹ thời gian, chưa cung cấp bằng chứng về năng lực. Biểu mẫu nêu rõ tổng phút trong ngày, cho phép chia nhỏ và không bắt buộc nghề hay công nghệ.
