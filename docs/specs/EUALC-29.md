# EUALC-29 · Xem trước cách sửa lỗi

[Jira US-USR-05](https://tanh11704.atlassian.net/browse/EUALC-29) ·
[PRD §5](https://tanh11704.atlassian.net/wiki/spaces/ENGLISH/pages/131129) ·
[Learning Methodology §6](https://tanh11704.atlassian.net/wiki/spaces/ENGLISH/pages/98691) ·
[Personality Engine](EUALC-28.md)

## AC1 · Hồ sơ học tập

Mở Cá nhân → Hồ sơ học tập, chọn phong cách và mức đùa. Bản xem trước
đổi ngay theo bản nháp. Chỉ nút lưu mới cập nhật hồ sơ. Không cần kết nối
đến nhà cung cấp AI để đổi bản xem trước.

Học viên A0–A1 nhìn thấy cùng câu “Yesterday I go to work.” và cách sửa
“Yesterday I went to work.”. Theo góp ý của english-teacher, lời giải thích
chỉ tập trung vào một lỗi ngữ pháp. Câu đùa nói về động từ, không nhắm vào
người học. Mức 0, HR Recruiter và IELTS Examiner không thêm câu đùa.
Các mức khác minh họa một lượt đủ điều kiện đùa theo quy tắc của EUALC-28.

Web và iOS dùng chung [nội dung mẫu](../../apps/web/src/content/personalityPreview.json).
Khi sửa nội dung, chạy `python3 apps/ios/scripts/strings.py` rồi
`python3 apps/ios/scripts/strings.py --check` để đồng bộ bản dịch iOS.

### Kiểm tra

Người dùng duyệt kế hoạch và chọn duyệt Red từng AC. Trước triển khai,
Vitest, Playwright và XCUITest đều mở được hồ sơ nhưng thiếu câu mẫu.
Người dùng đã duyệt Red AC1.

```sh
mise exec -- pnpm --dir apps/web test PersonalityPreview.test.tsx
mise exec -- pnpm --dir apps/web test:e2e personality-preview.spec.ts
```

Trên iOS dùng `xcodebuild test` với scheme `EnglishUnlocked` và
`-only-testing:EnglishUnlockedUITests/PersonalityPreviewUITests/testPreviewChangesBeforeSaving`.
Kiểm tra thủ công thêm độ dễ hiểu của từng giọng phản hồi và độ nổi bật
của câu đúng khi tăng cỡ chữ. Chưa đánh giá với người học thật.

Sau triển khai, Vitest và XCUITest duyệt đủ 32 tổ hợp. Playwright kiểm tra
đổi giọng và mức đùa trước khi lưu. Sửa cách tạo khóa bản dịch động của
hai Picker để iOS đọc tên lựa chọn thay vì mã nội bộ. Hồi quy web đạt
304 test Vitest và 5 test Playwright liên quan, lint và TypeScript đạt.
Kiểm tra giao diện web tiếng Việt ở 1280 px và tiếng Anh ở 375 px.

## AC2 · Lượt trò chuyện kế tiếp

Sau khi lưu hồ sơ giữa phiên, lượt kế tiếp dùng `personalityId` và `roastLevel`
mới. Lượt đang xử lý giữ nguyên lựa chọn cũ vì hồ sơ chỉ được đọc một lần
trước khi gọi model. Chưa có test chạy thử lại thật với nhà cung cấp.
Các tín hiệu an toàn của phiên như `seriousMode` không bị đặt lại.

`ProfileAwareGateway` trong `:app` đọc hai trường này qua `learner :: api` đúng
một lần cho mỗi lượt `CHAT_FAST` dùng prompt `personality/*`, rồi mới gọi
`ai-gateway`. Module `ai-gateway` không phụ thuộc `learner`. Người học chưa có
hồ sơ thì giữ giá trị do nơi gọi truyền vào. Tài khoản không hoạt động bị từ chối
trước khi gọi model.

Giá trị đã lưu luôn thắng giá trị của nơi gọi. Trước khi làm luồng phỏng vấn dùng
`CHAT_FAST` với `personality/*`, cần chốt có cho phép ép `HR_RECRUITER` hay không.

Prompt `personality/v1` vẫn là `DRAFT` và chưa có endpoint trò chuyện, nên AC2
được kiểm tra tại ranh giới `AiGateway`, chưa kiểm tra với model thật.

```sh
mise exec -- ./gradlew :app:test --tests '*PersonalityTurnIT' --tests '*ProfileAwareGatewayTest' --tests '*CoachingPreferencesIT' --tests '*ModularityTest'
```

Red: lượt kế tiếp vẫn nhận `FRIENDLY_MENTOR` mức 1 thay vì `STRICT_TEACHER`
mức 3. Người dùng đã duyệt Red AC2. Green: test đạt với PostgreSQL thật.
Refactor: truy vấn chỉ lấy hai trường cần thiết. Hồi quy phát hiện
`aigateway.api` chưa khai báo `@NamedInterface`, đã bổ sung `package-info.java`.

## Bổ sung sau /verify

| Thay đổi | Bằng chứng |
|---|---|
| iOS CI chạy khi sửa `personalityPreview.json` | Red: `test_runs_when_web_sources_of_ios_strings_change` báo thiếu đường dẫn trong `ios.yml` |
| Tiêu đề xem trước trên web là `h2` | Red: Vitest không tìm thấy heading cấp 2 |
| iOS tách câu sửa thành phần tử riêng | Red: XCUITest không tìm thấy câu sửa là phần tử riêng |
| iOS in đậm câu sửa và gắn giọng đọc tiếng Anh | `EnglishSpeechTests` chỉ khóa nhãn dùng chung, xanh ngay. In đậm và phần nối vào màn hồ sơ chưa có test tự động |
| Nhánh không có hồ sơ, chỉ có cài đặt ôn tập, prompt hoặc task khác, thiếu `userId`, tài khoản không hoạt động | Test bổ sung cho hành vi đã có, xanh ngay, không phải bằng chứng Red |

Test AC1 trên web và iOS kiểm tra đúng câu đùa của từng mức thay vì chỉ đếm số phản hồi.
Giọng đọc VoiceOver trên máy thật chưa được kiểm tra thủ công.
