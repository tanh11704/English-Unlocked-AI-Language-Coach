# EUALC-34 · Gõ đáp án khi ôn từ

[Jira US-VOC-10](https://tanh11704.atlassian.net/browse/EUALC-34) · [Ôn tập](EUALC-32.md) · [Learning Methodology](https://tanh11704.atlassian.net/wiki/spaces/ENGLISH/pages/98691)

Người dùng duyệt phương án A và gộp duyệt Red AC1 + AC2. Với thẻ MEANING có nghĩa tiếng Việt, dùng meaningVi để gợi nhớ và lemma làm đáp án. Bỏ khoảng trắng hai đầu và bỏ qua hoa thường khi so sánh. Chỉ gợi ý Hard cho lỗi cách đáp án đúng một phép sửa nếu đáp án dài từ 5 ký tự. Người học quyết định rating, trừ khi bấm “Chưa nhớ, xem đáp án” thì chỉ còn Again (xem [EUALC-29](EUALC-29.md)). Giữ nguyên API, dữ liệu và FSRS. Chấm theo thời gian nằm ngoài phạm vi đã chọn.

Theo english-teacher, người học A0–A1 cần tự nhớ từ trước khi xem đáp án và có thể chỉ ra ký tự cần sửa mà không phụ thuộc vào màu sắc. Chưa đánh giá trên người học.

## Trước khi sửa

- Web đạt 4/4 với `mise exec -- pnpm --dir apps/web test ReviewScreen ReviewSettings`.
- iOS đạt ReviewUITests/testRecallBeforeRating trên iPhone 18 Pro, iOS 27.2.

## Red web

Chạy từng dòng bằng `mise exec -- pnpm --dir apps/web test TypingReview --reporter=verbose -t "<bộ lọc>"` với [TypingReview.test.tsx](../../apps/web/src/app/%28shell%29/learn/TypingReview.test.tsx).

| Bộ lọc | Kỳ vọng | Lỗi thực tế |
|---|---|---|
| AC1 apple.*Chính xác | ` Apple ` đúng, không gợi ý Hard | Thiếu “quả táo” |
| AC1 apple.* aple | Thiếu p, gợi ý Hard | Thiếu “quả táo” |
| AC1 apple.* applee | Thừa e, gợi ý Hard | Thiếu “quả táo” |
| AC1 apple.* appla | Sai ký tự cuối, gợi ý Hard | Thiếu “quả táo” |
| AC1 book | bok sai vì book chỉ có 4 ký tự | Thiếu “quyển sách” |
| AC1 apple.* appel | Đảo hai ký tự cần hai phép sửa | Thiếu “quả táo” |
| AC1 chỉ | Chờ người học chọn Good rồi gửi đúng rating đó | Thiếu “quả táo” |
| AC2.*Thiếu | aple → apple, đánh dấu p cần thêm | Thiếu “quả táo” |
| AC2.*Thừa | applee → apple, đánh dấu e cần bỏ | Thiếu “quả táo” |
| AC2.*Thay | appla → apple, đánh dấu a và e | Thiếu “quả táo” |

Cả 10 ca đều dừng ở bước gợi nhớ. Màn hình hiển thị front ngay khi mở thẻ. Các kiểm tra sau khi nhập chưa chạy nên chưa thể kết luận về thuật toán và diff riêng lẻ.

## Lệnh iOS

Chạy baseline với `SUITE=ReviewUITests`, sau đó chạy [hai ca mới](../../apps/ios/EnglishUnlocked/EnglishUnlockedUITests/TypingReviewUITests.swift) bằng lệnh dưới đây. Baseline dùng cấu hình song song mặc định.

```sh
export DEVELOPER_DIR=$(python3 .github/scripts/select_xcode.py)
SUITE=TypingReviewUITests
xcodebuild test -project apps/ios/EnglishUnlocked/EnglishUnlocked.xcodeproj \
  -scheme EnglishUnlocked -destination 'platform=iOS Simulator,id=1508CB77-A39F-4230-A9F0-9A60F1FD8843' \
  -skipPackagePluginValidation CODE_SIGN_IDENTITY=- DEVELOPMENT_TEAM="" \
  -only-testing:EnglishUnlockedUITests/$SUITE -parallel-testing-enabled NO
```

## Red iOS

Cả hai test tạo thẻ thành công và vào Ôn tập. Tại dòng 38, mỗi test đều thất bại với “Cần hiện nghĩa trước khi gõ” vì không thấy “quả táo”.

- AC1 · `testAC1SuggestHardAndAllowGood` (75,022 giây) chưa đến bước nhập aple, xem gợi ý Hard và chọn Good.
- AC2 · `testAC2ShowMissingLetterAfterSubmission` (150,644 giây) chưa đến bước đối chiếu aple và apple sau khi nộp.

Sau hai lỗi assertion, Xcode báo xcrun không tìm thấy simctl khi thu thập thông tin lỗi. Cả hai ca đã chạy trên simulator.

## Triển khai

Với MEANING có meaningVi khác rỗng, cả web và iOS hiện nghĩa và ô gõ. Những thẻ còn lại giữ hành vi lật thẻ. Kiểm tra bằng nút hoặc Enter. Chỉ gửi cardId, clientReviewId và rating khi người học đã chọn. Câu trả lời chỉ ở bộ nhớ màn hình, giữ phản hồi khi thử lại và xóa khi đổi thẻ. Không thay đổi API, schema, FSRS hoặc prompt.

Sau khi bỏ khoảng trắng hai đầu, so từng cụm ký tự hiển thị, không phân biệt hoa thường. Loại phần đầu chung rồi phần cuối chung không chồng lên phần đầu. Nếu cả hai phần dư rỗng thì khớp. Nếu mỗi phần dư dài tối đa một ký tự và có ít nhất một bên khác rỗng thì có đúng một phép thêm, xóa hoặc thay. Mọi trường hợp khác cần ít nhất hai phép sửa. Độ dài tối thiểu 5 tính theo lemma. Không coi đảo vị trí là một phép sửa.

Phần khác nhau được gạch ngang trên câu đã nhập và gạch dưới trên đáp án. Với nhiều lỗi, đánh dấu cả khoảng từ lỗi đầu tới lỗi cuối. Với một lỗi, kèm mô tả bằng chữ, kể cả khi từ quá ngắn để được gợi ý Hard.

### Kiểm chứng phép so sánh

- Web đạt 10/10 ca Red ban đầu với `mise exec -- pnpm --dir apps/web test TypingReview --reporter=verbose`. Sau khi xanh, tách hàm xử lý nộp đáp án và điều kiện hiển thị nút lật thẻ khỏi danh sách rating.
- Bổ sung 6 ví dụ kiểm thử logic tương ứng trên mỗi nền tảng. Kiểm tra độc lập bằng chương trình tạm dùng Node và Swift, sinh mọi chuỗi không rỗng dài 1–6 trên bảng chữ cái hai ký tự. Đối chiếu 126 × 126 cặp mỗi nền tảng với khoảng cách Levenshtein tính bằng quy hoạch động. Cả hai khớp 15.876/15.876. Node test coverage và llvm-cov ghi nhận 100% dòng của typingAnswer.ts và TypingAnswer.swift trong phép kiểm tra này.

### Hồi quy web và backend

- `mise exec -- pnpm --dir apps/web test --maxWorkers=2` đạt 298/298 sau refactor. `mise exec -- pnpm --dir apps/web lint` và `mise exec -- pnpm --dir apps/web exec tsc --noEmit` đạt.
- `mise exec -- pnpm --dir apps/web test:e2e --workers=1` build production thành công và đạt 26/26. [Playwright](../../apps/web/e2e/typing-review.spec.ts) kiểm tra ở 375 và 1280 px, nhập khoảng trắng, Enter, hiển thị chữ thiếu, chọn Good bằng phím 3, mất mạng, thử lại cùng ID và xóa câu trả lời trên thẻ tiếp theo.
- Gradle ban đầu dùng cache. Chạy lại toàn bộ tác vụ gặp lỗi Testcontainers không tìm thấy Docker ở bước generateJooq. Dùng socket OrbStack như EUALC-32 và yêu cầu chạy lại riêng hai tác vụ test. Kết quả 1/1 SRS, 167/167 app, gồm 8 ca ArchitectureTest và ClockArchitectureTest. Không bỏ qua test.

```sh
export DOCKER_HOST="$(docker context inspect --format '{{.Endpoints.docker.Host}}')"
export TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE=/var/run/docker.sock
mise exec -- ./gradlew --max-workers=2 :modules:srs:test --rerun :app:test --rerun
```

### Green iOS

Lần đầu XCUITest mất focus bàn phím ở ô tên bộ thẻ trước khi vào màn ôn tập. Đã dừng lần chạy đó và thử một simulator tạm. Simulator tạm chậm ở bước khởi động nên đã dọn sau khi build, rồi dùng lại iPhone 18 Pro iOS 27.2 với bản vừa biên dịch. Không thay đổi assertion. Chạy lại theo lệnh iOS ở trên với `test-without-building` thay cho `test`, kèm `-only-testing:EnglishUnlockedTests/TypingAnswerTests`.

- TypingAnswerTests/testSpellingAndChangedRange đạt cả 6 trường hợp.
- AC1 · testAC1SuggestHardAndAllowGood đạt trong 87,138 giây.
- AC2 · testAC2ShowMissingLetterAfterSubmission đạt trong 57,423 giây.
- Từ 01/01/2027, hai test này gộp thành `testShowMissingLetterSuggestHardAndAllowGood` để iOS CI mở app ít lần hơn, các điều kiểm tra giữ nguyên.
- `python3 apps/ios/scripts/strings.py --check` đạt.
- Hồi quy với `test-without-building -only-testing:EnglishUnlockedTests -only-testing:EnglishUnlockedUITests/ReviewUITests` đạt 132/132 unit test và testRecallBeforeRating (51,199 giây). Không chạy toàn bộ UI suite. Chưa kiểm tra thủ công VoiceOver và Dynamic Type.
