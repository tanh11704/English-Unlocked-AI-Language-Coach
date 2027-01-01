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
`-only-testing:EnglishUnlockedUITests/PersonalityPreviewUITests/testPreviewLabelsSentencesAndChangesBeforeSaving`.
Kiểm tra thủ công thêm độ dễ hiểu của từng giọng phản hồi và độ nổi bật
của câu đúng khi tăng cỡ chữ. Chưa đánh giá với người học thật.

Sau triển khai, Vitest và unit test iOS (`LearnerDraftTests`) duyệt đủ 32 tổ hợp. XCUITest chỉ kiểm tra hai ô chọn
đổi được phần xem trước, để iOS CI nằm trong giới hạn 30 phút. Playwright kiểm tra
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

## Sửa trải nghiệm học sau rà soát UX

Người dùng chọn sửa trong cùng PR, commit riêng, và duyệt Red theo từng lát.
Không đổi API, dữ liệu hay FSRS. english-teacher đã góp ý cách hỏi và câu chữ.

| Lát | Hành vi | Nền tảng |
|---|---|---|
| A. Ôn tập | “Chưa nhớ, xem đáp án” khi ô còn trống. Con trỏ có sẵn ở từng thẻ. “Thẻ 1/2” chỉ tăng khi lưu thành công. Ôn xong gợi ý nói một câu. Bốn nút chấm không bị che ở 375 px | Web, iOS |
| B. Trang chủ | Một lần chạm để ôn tập hoặc tạo bộ thẻ đầu tiên. Chưa có thẻ đến hạn thì mời thêm thẻ. Lỗi tải thì mời thử lại, không suy ra là chưa có bộ thẻ | Web, iOS |
| C. Luyện AI | Nói rõ trò chuyện sắp có, “Chọn chủ đề” mở thẳng form | Web, iOS |
| D. Nội dung chưa lưu | Hỏi trước khi Hủy, đổi tab, đăng xuất, tải lại hoặc đóng trang. Phiên đã xóa thì luôn rời trang, không hỏi | Web |
| E. Dễ đọc | Viền ô nhập trong Cá nhân đạt 3:1, mặt sau thẻ đậm hơn, nhãn Hard và Roast có tiếng Việt | Web, iOS |
| F. Bản xem trước | Nhãn câu cần sửa và câu đã sửa. Giáo viên nghiêm khắc nêu một điểm đúng trước khi sửa | Web, iOS |

### Quyết định của người dùng

- Sau “Chưa nhớ, xem đáp án” chỉ chấm được Again. Đây là ngoại lệ của
  [EUALC-34](https://tanh11704.atlassian.net/browse/EUALC-34), nơi người học tự
  chọn mức, vì chấm Hard trở lên cho từ vừa quên làm lịch ôn sai.
- “Nghiêm túc giúp tôi” (PER-03, EUALC-28) tạm ẩn vì chưa có trò chuyện để áp dụng.
  Component vẫn giữ. EUALC-36 cần gắn lại nút và viết lại test đầu cuối.

### Bằng chứng

Mỗi hành vi có test đỏ trước khi viết code, trừ màu mặt sau thẻ trên iOS (so ảnh).
Red lát E đo được tương phản viền 1,42:1 ở giao diện sáng và 1,72:1 ở giao diện tối.
Các lỗi phát hiện thêm khi làm và khi reviewer rà soát cũng có test đỏ trước khi sửa:

- Bàn phím iOS che nút “Chưa nhớ, xem đáp án”. iOS CI trên iPhone màn thấp cho thấy lần sửa
  đầu chưa đủ, nên hai nút được ghim ngay trên bàn phím.
- Hộp thoại hiện hai lần khi hai form cùng chưa lưu.
- Đăng xuất khi chưa lưu có thể giữ hồ sơ trên màn hình dù phiên đã xóa, kể cả từ tab khác.
- Trang chủ iOS mở tab Học nhưng kẹt ở màn ôn tập cũ.
- Tải lại trang sau khi hủy tạo bộ thẻ lại mở form.

```sh
mise exec -- pnpm --dir apps/web test
mise exec -- pnpm --dir apps/web test:e2e
.github/scripts/ios-ci.sh
```

Chưa chặn nút Back của trình duyệt khi có nội dung chưa lưu. Đổi tab đúng lúc đang lưu
vẫn bị hỏi dù yêu cầu có thể thành công.
Thông báo VoiceOver sau “Chưa nhớ” trên iOS chưa có test tự động.
Trạng thái lỗi tải của Trang chủ iOS chưa có test tự động.
Chưa kiểm tra VoiceOver trên máy thật và chưa đánh giá với người học A0–A1.
