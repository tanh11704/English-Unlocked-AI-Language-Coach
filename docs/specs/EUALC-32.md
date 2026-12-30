# EUALC-32 · Review với FSRS-5

[US-VOC-03](https://tanh11704.atlassian.net/browse/EUALC-32) · Phương án A, duyệt Red riêng từng AC. [ADR-008](../adr/ADR-008-fsrs-kotlin-swift.md) áp dụng Kotlin và Swift. Ngoại lệ khởi tạo engine và [vector chung](../../tests/fsrs/README.md) đã được duyệt. Giữ nguyên fixture sau khởi tạo.

## AC3 · Engine

Cả hai nền tảng đã tái hiện Red ở lượt Again đầu tiên (NEW thay vì LEARNING), sau đó qua 18 chuỗi, tổng cộng 96 lượt mỗi nền tảng. Xem [tài liệu SRS](../../backend/modules/srs/README.md). Kết quả chứng minh tính nhất quán của lịch trong các chuỗi này.

## AC1 · Thiết kế cho lượt ôn online

Theo [FSRS Spec](https://tanh11704.atlassian.net/wiki/spaces/ENGLISH/pages/66030), [UI/UX §3.6](https://tanh11704.atlassian.net/wiki/spaces/ENGLISH/pages/131198) và [OpenAPI](../../api/API_SPEC.yaml), vào Ôn tập từ tab Học. Người học thử nhớ trước khi xem mặt sau. Sau khi lật, mỗi nút Again, Hard, Good, Easy có khoảng ôn riêng. Với thẻ mới, Hard là 330 giây (5 phút 30 giây). Hướng dẫn phân biệt quên hoàn toàn (Again) với nhớ đúng nhưng khó (Hard). Chưa có đánh giá thủ công trên người học.

- GET /api/v1/reviews/due trả thẻ đến hạn của người học và bốn khoảng dự kiến tính bằng giây. Đọc không ghi trạng thái. SRS lấy nội dung thẻ còn hoạt động qua vocabulary.api theo chủ sở hữu.
- POST /api/v1/reviews nhận cardId, rating và clientReviewId. Server dùng Clock UTC. Với cùng trạng thái, retention và thời gian đã trôi qua tính theo ngày FSRS, dùng lại cùng mẫu fuzz để khoảng thực tế khớp preview. R được tính ngay trước lượt ôn.
- Theo [Database Design §2.2](https://tanh11704.atlassian.net/wiki/spaces/ENGLISH/pages/131106) và [quyền sở hữu đã áp dụng ở EUALC-31](EUALC-31.md), srs sở hữu cả card_state và review_log. Bổ sung bước học vào card_state. Cập nhật trạng thái và ghi log trong cùng transaction, không FK xuyên schema.
- Log lưu định danh người học, thẻ và lượt ôn, rating, trạng thái trước, thời điểm ôn và dữ liệu kết quả cần thiết để trả lại đúng phản hồi khi gửi lại. Ràng buộc duy nhất client_review_id. Cùng ID nhưng thay rating hay thẻ trả 409. Không lưu nội dung thẻ trong log. Thẻ của người khác trả 404 như thẻ không tồn tại.
- Offline sync thuộc EUALC-84. Thiết lập retention thuộc AC2.

### Bằng chứng Red AC1

Baseline trước đổi contract đạt 8 ca CardGenerationTest, 19 ca Vitest liên quan và VocabularyUITests trên simulator. Đã sinh lại contract Kotlin, kiểu web và client Swift.

| Kiểm tra | Kết quả quan sát |
|---|---|
| previewIsReadOnly | GET trả 404 thay vì 200 |
| ratingsMatchPreview, từng rating AGAIN, HARD, GOOD, EASY | Cả bốn dừng ở GET 404 thay vì 200 |
| againRelearns | POST Easy đầu tiên trả 404 thay vì 200 |
| replayDoesNotDuplicate | POST Good đầu tiên trả 404 thay vì 200 |
| protectsAnotherLearner | GET của người học thứ hai trả 404 thay vì danh sách rỗng 200 |
| rejectsUnknownRating | POST trả 404 thay vì 400 |
| ContractRulesTest | C4 phát hiện ReviewApi có 0 controller. Bốn test còn lại đạt |
| BFF GET reviews/due và POST reviews | Từng route trả 404 thay vì 200 |
| ReviewScreen.test.tsx | Tab Học thiếu nút Ôn tập |

Các assertion về trạng thái, lưu lịch, replay và nội dung sau khi lật chỉ được kiểm chứng khi luồng chạy tới chúng.

```sh
export DOCKER_HOST="$(docker context inspect --format '{{.Endpoints.docker.Host}}')"
export TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE=/var/run/docker.sock
for method in previewIsReadOnly ratingsMatchPreview againRelearns replayDoesNotDuplicate protectsAnotherLearner rejectsUnknownRating; do
  mise exec -- ./gradlew :app:test --tests "*ReviewIntegrationTest.$method"
done
mise exec -- ./gradlew :app:test --tests '*ContractRulesTest' :app:detekt :app:ktlintCheck --continue
mise exec -- pnpm --dir apps/web test reviews.test.ts -t 'GET reviews/due'
mise exec -- pnpm --dir apps/web test reviews.test.ts -t 'POST reviews'
mise exec -- pnpm --dir apps/web test ReviewScreen.test.tsx -t 'tự nhớ'
```

Trên iPhone 18 Pro iOS 27.2, ReviewUITests.testRecallBeforeRating tạo bộ Drinks và thẻ water thành công, quay về tab Học rồi thất bại ở dòng 36 do thiếu nút Ôn tập. Xcode báo không tìm thấy simctl lúc thu thập chẩn đoán sau assertion. Lệnh từ gốc dự án, với SIMULATOR_ID lấy từ xcodebuild -showdestinations:

```sh
export DEVELOPER_DIR="$(python3 .github/scripts/select_xcode.py)"
cd apps/ios/EnglishUnlocked
xcodebuild test -parallel-testing-enabled NO -project EnglishUnlocked.xcodeproj \
  -scheme EnglishUnlocked -derivedDataPath "$PWD/build/DerivedData" -skipPackagePluginValidation \
  -destination "platform=iOS Simulator,id=$SIMULATOR_ID" CODE_SIGN_IDENTITY=- DEVELOPMENT_TEAM="" \
  -only-testing:EnglishUnlockedUITests/ReviewUITests/testRecallBeforeRating
```

### AC1 · Ranh giới và lưu trữ

Giữ chiều phụ thuộc vocabulary → srs.api của EUALC-31 để tránh vòng phụ thuộc. Vocabulary điều phối HTTP, xác thực chủ sở hữu và lấy nội dung các thẻ đang hoạt động trong một truy vấn. Cho phép tự đánh giá bằng mặt trước và mặt sau. Loại thẻ LISTENING chưa có audio nên chưa đưa vào hàng ôn theo EUALC-31. SRS không truy vấn bảng của vocabulary.

Thêm learning_step vào srs.card_state. srs.review_log dùng client_review_id làm khóa chính, lưu user_id, card_id, rating, state_before, reviewed_at, state_after, due, difficulty, stability và retrievability_before. Khóa dòng thẻ khi ghi. Trả lại snapshot của lượt cũ nếu trùng yêu cầu. Lấy mẫu fuzz xác định từ ID thẻ và số lần ôn. Mọi thời điểm lưu tới microsecond theo PostgreSQL.

### AC1 · Green và hồi quy

Đã triển khai hai endpoint theo [OpenAPI](../../api/API_SPEC.yaml). [ReviewService](../../backend/modules/vocabulary/src/main/kotlin/com/englishunlocked/vocabulary/application/ReviewService.kt) điều phối nội dung từ vocabulary và tiến độ từ [ReviewScheduler](../../backend/modules/srs/src/main/kotlin/com/englishunlocked/srs/api/ReviewScheduler.kt). Dùng `Clock` UTC ở SRS, giữ R trước lượt ôn trong snapshot. GET chỉ lấy thẻ đến hạn. POST có thể ghi lượt sớm, không phụ thuộc đồng hồ cơ sở dữ liệu. Với cùng clientReviewId, thẻ và rating, retry chỉ trả lại kết quả đã lưu. Để tương thích với EUALC-31, LEARNING chưa có last_review có thể chưa có learning_step. Sau khi ôn, bước học phải hợp lệ.

- [ReviewIntegrationTest](../../backend/app/src/test/kotlin/com/englishunlocked/srs/ReviewIntegrationTest.kt) đạt 9/9. ContractRulesTest đạt 5/5, gồm C4. Lệnh `mise exec -- ./gradlew :app:test --tests '*ReviewIntegrationTest' --tests '*ContractRulesTest' :modules:srs:detekt :modules:vocabulary:detekt --continue`.
- Web đạt 268/268 Vitest và 22/22 Playwright production. TypeScript và ESLint đạt. Các lệnh từ thư mục gốc dùng `mise exec -- pnpm --dir apps/web` với `gen:api`, `test`, `lint`, `exec tsc --noEmit` và `test:e2e --workers=1`.
- [Playwright](../../apps/web/e2e/review.spec.ts) cũng đạt 2/2 với cấu hình tạm dùng pnpm run dev. Dùng stub trên 375 và 1280 px. Đăng nhập, vào Học → Ôn tập, kiểm tra loading rồi mặt trước. Space hiện đáp án và bốn khoảng ôn. Nhấn 3 chọn Good, ngắt mạng ở POST đầu tiên rồi thử lại. Hai request cùng ID và nội dung. Kiểm tra danh sách trống sau khi lưu. Đã xem ảnh hai kích thước.
- [ReviewUITests](../../apps/ios/EnglishUnlocked/EnglishUnlockedUITests/ReviewUITests.swift) trên simulator iPhone 18 Pro iOS 27.2 đạt sau khi chạy lại bằng test-without-building. Lần đầu lỗi focus lúc nhập tên bộ thẻ. Không đổi test. Dùng dữ liệu Debug với engine Swift, chưa kết nối thiết bị thật đến backend. Thử lại khi mất mạng sử dụng cùng clientReviewId trong phiên hiện tại. Không lưu hàng đợi offline.

### Hồi quy sau Green AC1

- `mise exec -- ./gradlew build :modules:srs:jacocoTestReport --continue` đã qua. 151/151 test của :app:test, gồm 8/8 CardGenerationTest và các kiểm tra ArchUnit. JaCoCo SRS domain 96/96 dòng. Lần chạy đầu phát hiện ràng buộc learning_step của migration mới không tương thích với hai ca EUALC-31. Đã sửa migration mới để đọc được trạng thái LEARNING chưa có last_review.
- `.github/scripts/ios-ci.sh` đã chạy qua 129 unit test và 4 UI test, gồm ReviewUITests. `python3 apps/ios/scripts/strings.py --check` đạt.
- So sánh cây YAML với HEAD xác nhận không thay đổi path, schema và response đã có. Máy chưa có oasdiff. Kiểm tra liên kết nội bộ và `git diff --check` đạt.
- Xcode build Release thành công. Kiểm tra Mach-O xác nhận không có auth giả trong bản Release.

## AC2 · Mục tiêu ghi nhớ

Theo [FSRS Spec §3](https://tanh11704.atlassian.net/wiki/spaces/ENGLISH/pages/66030) và phương án A, mức mặc định là 90%, điều chỉnh từ 80% đến 97% kể cả hai biên. Giải thích đây là xác suất mong muốn nhớ được thẻ lúc đến hạn. Đề xuất bước 1 điểm phần trăm theo độ chính xác numeric(3,2) trong [Database Design](https://tanh11704.atlassian.net/wiki/spaces/ENGLISH/pages/131106). Dùng giới hạn của AC2 thay cho 0.70–0.99 trong thiết kế cũ. Chưa đo hiệu quả ghi nhớ thực tế.

GET và PUT /api/v1/me/review-settings dùng desiredRetention dạng tỉ lệ, ví dụ 0.90 cho 90%. [OpenAPI](../../api/API_SPEC.yaml) quy định dữ liệu không hợp lệ trả 400 INVALID_REQUEST. Kotlin, web và Swift đã sinh lại từ contract. Learner sở hữu learner_profile.desired_retention. SRS cần lấy mục tiêu qua learner.api cho preview và submit. Không sửa trọng số FSRS, vector, lịch đã lưu hoặc kết quả trả lại khi retry.

[Hồ sơ học tập](EUALC-26.md) yêu cầu có mục tiêu học. Cần giữ GET learner-profile trả 204 khi chỉ lưu retention và chưa thiết lập hồ sơ. Khi lưu hồ sơ sau đó phải giữ nguyên retention. Cập nhật retention cũng phải giữ nguyên các trường hồ sơ và không ảnh hưởng tài khoản khác.

### Red AC2

Trước khi đổi contract, 13 LearnerProfileIT, 9 ReviewIntegrationTest, 5 ContractRulesTest, 13 Vitest liên quan và ReviewUITests.testRecallBeforeRating đều đạt.

| Kiểm tra | Kỳ vọng và kết quả tại Red |
|---|---|
| defaultsBeforeOnboarding | GET mặc định 0.90, nhận 404 thay vì 200 |
| savesRetention | PUT 0.80, 0.91, 0.97 đều nhận 404 thay vì 200 |
| rejectsInvalidRetention | PUT 0.79, 0.98, 0.905, null và thiếu trường đều nhận 404 thay vì 400 |
| keepsSettingsIndependent | PUT 0.97 trả 404, chưa chạy tới kiểm tra hồ sơ và chủ sở hữu |
| appliesRetentionToPreviewAndReview | Tạo thẻ và lấy preview mặc định thành công, PUT 0.80 trả 404. Chưa kiểm tra được khoảng Easy ở 97% < 90% < 80%, due và replay |
| ContractRulesTest | C4 phát hiện ReviewSettingsApi có 0 controller. Bốn kiểm tra khác đạt |
| BFF GET và PUT | Mỗi route trả 404 thay vì 200 |
| Web ReviewSettings | Màn hình ôn đã hiện mặt trước nhưng chưa có nút Cài đặt ôn tập |
| iOS ReviewSettingsUITests.testRetentionPersists | Đã vào Ôn tập, thiếu nút Cài đặt ôn tập ở dòng 12 trên iPhone 18 Pro iOS 27.2 |

[Backend](../../backend/app/src/test/kotlin/com/englishunlocked/srs/ReviewSettingsTest.kt) · [Web](../../apps/web/src/app/%28shell%29/learn/ReviewSettings.test.tsx) · [BFF](../../apps/web/src/app/bff/%5B...path%5D/reviewSettings.test.ts) · [iOS](../../apps/ios/EnglishUnlocked/EnglishUnlockedUITests/ReviewSettingsUITests.swift). Detekt, ktlintCheck, TypeScript và ESLint trên các file test mới đều đạt.

Lệnh từ thư mục gốc với Docker đã cấu hình như AC1 và SIMULATOR_ID chọn theo xcodebuild -showdestinations.

```sh
for method in defaultsBeforeOnboarding savesRetention rejectsInvalidRetention keepsSettingsIndependent appliesRetentionToPreviewAndReview; do
  mise exec -- ./gradlew :app:test --tests "*ReviewSettingsTest.$method"
done
mise exec -- ./gradlew :app:test --tests '*ContractRulesTest' :app:detekt :app:ktlintCheck --continue
for name in 'GET review-settings' 'PUT review-settings' 'mục tiêu ghi nhớ'; do
  mise exec -- pnpm --dir apps/web test ReviewSettings.test.tsx reviewSettings.test.ts -t "$name"
done
export DEVELOPER_DIR="$(python3 .github/scripts/select_xcode.py)"
cd apps/ios/EnglishUnlocked
xcodebuild test -parallel-testing-enabled NO -project EnglishUnlocked.xcodeproj \
  -scheme EnglishUnlocked -derivedDataPath "$PWD/build/DerivedData" -skipPackagePluginValidation \
  -destination "platform=iOS Simulator,id=$SIMULATOR_ID" CODE_SIGN_IDENTITY=- DEVELOPMENT_TEAM="" \
  -only-testing:EnglishUnlockedUITests/ReviewSettingsUITests/testRetentionPersists
```

### AC2 · Green, Refactor và hồi quy

Đã triển khai `GET`/`PUT /api/v1/me/review-settings` và tích hợp mục tiêu ghi nhớ vào `srs` mà không sửa test Red AC2, migration cũ, engine FSRS hay `tests/fsrs/vectors.json`.

- **CSDL & Backend**: [Migration V202612300002](../../backend/app/src/main/resources/db/migration/V202612300002__learner_desired_retention.sql) thêm `learner.learner_profile.desired_retention numeric(3, 2) NOT NULL DEFAULT 0.90 CHECK (desired_retention BETWEEN 0.80 AND 0.97)`. [DesiredRetention](../../backend/modules/learner/src/main/kotlin/com/englishunlocked/learner/domain/DesiredRetention.kt) kiểm tra biên 80%–97% theo bước 1 điểm phần trăm. [JooqProfileRepository](../../backend/modules/learner/src/main/kotlin/com/englishunlocked/learner/infrastructure/JooqProfileRepository.kt) trả `null` khi `goals` rỗng để giữ `GET learner-profile` trả `204` nếu người học mới chỉ lưu retention. [ReviewSettingsController](../../backend/modules/learner/src/main/kotlin/com/englishunlocked/learner/presentation/ReviewSettingsController.kt) dùng chung `currentLearner()` với [LearnerController](../../backend/modules/learner/src/main/kotlin/com/englishunlocked/learner/presentation/LearnerController.kt). [ScheduleReviews](../../backend/modules/srs/src/main/kotlin/com/englishunlocked/srs/application/ScheduleReviews.kt) đọc retention qua [ReviewSettingsQueries](../../backend/modules/learner/src/main/kotlin/com/englishunlocked/learner/api/ReviewSettingsQueries.kt) cho `due` và lượt ôn mới sau bước kiểm tra replay theo `clientReviewId`. Đã sửa lỗi Detekt `ReturnCount` trong `JooqProfileRepository.kt` (giữ nguyên hành vi).
- **Web**: Mở allowlist `GET`/`PUT api/v1/me/review-settings` tại [BFF route](../../apps/web/src/app/bff/%5B...path%5D/route.ts), thêm 7 key microcopy đồng bộ trong [vi.json](../../apps/web/messages/vi.json) và [en.json](../../apps/web/messages/en.json), và bổ sung panel cài đặt ôn tập (tải khi mở, giữ lựa chọn khi lỗi lưu, tải lại hàng ôn và ẩn mặt sau sau khi lưu thành công, vô hiệu phím tắt ôn khi panel đang mở) trong [ReviewScreen.tsx](../../apps/web/src/app/%28shell%29/learn/ReviewScreen.tsx).
- **iOS**: Thêm 6 key dùng chung trong [strings.py](../../apps/ios/scripts/strings.py) và sinh lại `Localizable.xcstrings`. Bổ sung `reviewSettings()`/`saveReviewSettings(_:)` và `previewRetention` vào [VocabularyRepository.swift](../../apps/ios/EnglishUnlocked/Features/Vocabulary/Data/VocabularyRepository.swift). Tại [ReviewScreen.swift](../../apps/ios/EnglishUnlocked/Features/Review/Presentation/ReviewScreen.swift), khi chạy `ReviewSettingsUITests.testRetentionPersists` lần đầu với `Picker(.menu)`, popover `UIMenu` (520pt) trên iPhone 18 Pro iOS 27.2 cuộn ẩn `80%–83%` ngoài cây accessibility. Đã đổi sang hàng mở rộng inline kèm `LazyVGrid` 18 nút (`80%–97%`) để hiển thị đồng thời cả 18 mức và đạt `PASS` mà không sửa test Red AC2.
- **Refactor & kiểm thử bổ sung**: Thêm [DesiredRetentionTest](../../backend/modules/learner/src/test/kotlin/com/englishunlocked/learner/domain/DesiredRetentionTest.kt), bật JaCoCo cho `modules:learner` (`LINE >= 0.80`), thêm [ReviewSettingsTests.swift](../../apps/ios/EnglishUnlocked/EnglishUnlockedTests/ReviewSettingsTests.swift) (Debug in-memory), bổ sung Playwright E2E AC2 ở 375px và 1280px trong [review.spec.ts](../../apps/web/e2e/review.spec.ts), cập nhật [README learner](../../backend/modules/learner/README.md) và [README srs](../../backend/modules/srs/README.md).

| Kiểm tra hồi quy | Kết quả thực tế |
|---|---|
| Backend `./gradlew build :modules:srs:jacocoTestReport :modules:learner:jacocoTestReport --continue` | ✅ `BUILD SUCCESSFUL` |
| `:app:test` (gồm `ReviewSettingsTest` 11/11, `ReviewIntegrationTest` 9/9, `LearnerProfileIT` 13/13, `CardGenerationTest` 8/8, `ContractRulesTest` 5/5, `ModularityTest` 2/2, `ModuleBoundaryTest` 6/6, `ClockArchitectureTest` 3/3, `ArchitectureTest` 5/5) | ✅ 162/162 |
| `:modules:srs:test` (`FsrsVectorTest`) / `:modules:learner:test` (`ProfileTest`, `DesiredRetentionTest`) | ✅ 1/1 · 7/7 |
| JaCoCo domain `srs` / `learner` | ✅ 96/96 (100%) · 26/26 (100%) |
| Web Vitest / ESLint / TypeScript / build production | ✅ 271/271 (38 file) · Pass |
| Web Playwright (`--workers=1`, gồm AC2 ở 375px và 1280px) | ✅ 24/24 |
| iOS `strings.py --check` & `.github/scripts/ios-ci.sh` (unit, UI, Release) | ✅ Unit 131/131 (gồm 2/2 `ReviewSettingsTests`), UI 5/5 (gồm `ReviewUITests`, `ReviewSettingsUITests`), Release build thành công, không chứa auth giả |
| `tests/fsrs/vectors.json` SHA-256 | ✅ `cb0a91c4a9458801a2cee1b111020df99b36d050bbd187b78a924b33ecf53f6e` |

**Lưu ý phạm vi:** Web E2E dùng stub backend (đã kiểm tra ảnh `review-settings.png` ở 375px và 1280px: bố cục gọn, tương phản tốt, không tràn ngang). iOS UI/unit test chạy với dữ liệu Debug in-memory trên simulator iPhone 18 Pro iOS 27.2. Chưa đánh giá thực tế trên thiết bị thật kết nối backend hoặc đo hiệu quả ghi nhớ.

**Tiến độ story:** AC3 🟢 · AC1 🟢 · AC2 🟢 · AC4 ⏳ (tiếp theo: Red AC4 — review khi AI down).

## AC4 · Review khi AI provider tắt

Dùng toggle cấu hình `ai.provider.enabled` (mặc định `true`). Khi đặt `false`, `GatewayConfiguration` không đăng ký bean `OpenAiAdapter` và `AiGateway` trả `null` trước khi đi vào provider ngay cả khi `ai.ai_model_config` có route đang bật, không ghi thêm dòng nào vào `ai.ai_usage_log`. Không đổi [OpenAPI](../../api/API_SPEC.yaml), migration hay giao diện Web/iOS vì luồng ôn không gọi AI. Ràng buộc kiến trúc **R3** trong [ModuleBoundaryTest](../../backend/app/src/test/kotlin/com/englishunlocked/architecture/ModuleBoundaryTest.kt) và [ModularityTest](../../backend/app/src/test/kotlin/com/englishunlocked/architecture/ModularityTest.kt) tiếp tục khóa `srs` không phụ thuộc `ai-gateway`.

### Red AC4

Baseline trước khi viết test đạt `AiGatewayIT` 1/1, `ModuleBoundaryTest` 6/6, `ReviewIntegrationTest` 9/9 và `ReviewSettingsTest` 11/11.

| Kiểm tra | Kỳ vọng và kết quả tại Red |
|---|---|
| `toggleDisablesAiProviderEvenWithActiveRoute` | Kỳ vọng `AiGateway.execute` trả `null`, không tạo `OpenAiAdapter` và không ghi `ai.ai_usage_log` dù `ai.ai_model_config` có route `GRAMMAR_CORRECT` đang bật. Thực tế 🔴 FAIL ở dòng 112: `java.lang.IllegalStateException: Missing prompt resource` do `DefaultAiGateway` vẫn đi vào `RecordedProvider` khi `ai.provider.enabled=false` |
| `reviewRunsWhenAiProviderIsToggledOff` | Kỳ vọng `OpenAiAdapter` không tồn tại khi `ai.provider.enabled=false`, sau đó health UP, lưu retention `0.85`, tạo thẻ `coffee`/`cà phê`, preview, submit `EASY` và replay đều thành công với `ai.ai_usage_log` không đổi. Thực tế 🔴 FAIL ở dòng 120: `AssertionFailedError: Expected null but actual was com.englishunlocked.aigateway.infrastructure.OpenAiAdapter@248f1090`. Các assertion phía sau sẽ được kiểm chứng ở Green AC4 |

[ReviewAiDownTest](../../backend/app/src/test/kotlin/com/englishunlocked/srs/ReviewAiDownTest.kt). `:app:detekt` và `:app:ktlintCheck` đều đạt. `tests/fsrs/vectors.json` giữ nguyên SHA-256 `cb0a91c4a9458801a2cee1b111020df99b36d050bbd187b78a924b33ecf53f6e`. Chưa sửa code production nào cho AC4.

Lệnh từ thư mục gốc với Docker đã cấu hình như AC1:

```sh
export DOCKER_HOST="$(docker context inspect --format '{{.Endpoints.docker.Host}}')"
export TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE=/var/run/docker.sock
for method in toggleDisablesAiProviderEvenWithActiveRoute reviewRunsWhenAiProviderIsToggledOff; do
  mise exec -- ./gradlew :app:test --tests "*ReviewAiDownTest.$method"
done
mise exec -- ./gradlew :app:detekt :app:ktlintCheck --continue
```

### AC4 · Green, Refactor và hồi quy

Đã gắn `@ConditionalOnProperty(name = ["ai.provider.enabled"], havingValue = "true", matchIfMissing = true)` lên `openAiAdapter` và `aiGateway` trong [GatewayConfiguration.kt](../../backend/modules/ai-gateway/src/main/kotlin/com/englishunlocked/aigateway/infrastructure/GatewayConfiguration.kt) (giữ nguyên chữ ký `aiGateway(db, telemetry, adapter)` để tương thích `GatewayIntegrationTest`), đồng thời thêm bean `disabledAiGateway` (`havingValue = "false"`) trả `null` cho mọi lời gọi `AiGateway.execute`. Không sửa [ReviewAiDownTest.kt](../../backend/app/src/test/kotlin/com/englishunlocked/srs/ReviewAiDownTest.kt), [OpenAPI](../../api/API_SPEC.yaml), migration, Web, iOS, engine FSRS hay [vectors.json](../../tests/fsrs/vectors.json).

- **Refactor & tài liệu**: Thêm [GatewayToggleTest.kt](../../backend/modules/ai-gateway/src/test/kotlin/com/englishunlocked/aigateway/GatewayToggleTest.kt) (2 test bằng `ApplicationContextRunner`: mặc định đăng ký `OpenAiAdapter`, đặt `ai.provider.enabled=false` thì không có `OpenAiAdapter` và `AiGateway.execute` trả `null`). Lần chạy đầu `defaultEnablesOpenAiAdapter` thiếu `ApplicationConversionService` để parse `"10s"` sang `Duration`; đã bổ sung `ApplicationConversionService.getSharedInstance()` trong test và `:modules:ai-gateway:check` đạt. Đã cập nhật [README ai-gateway](../../backend/modules/ai-gateway/README.md).

| Kiểm tra | Kết quả thực tế |
|---|---|
| `ReviewAiDownTest` (`toggleDisablesAiProviderEvenWithActiveRoute`, `reviewRunsWhenAiProviderIsToggledOff`) | ✅ 2/2 |
| `:app:test` (gồm `ReviewAiDownTest` 2/2, `AiGatewayIT` 1/1, `ReviewSettingsTest` 11/11, `ReviewIntegrationTest` 9/9, `LearnerProfileIT` 13/13, `CardGenerationTest` 8/8, `ContractRulesTest` 5/5, `ModularityTest` 2/2, `ModuleBoundaryTest` 6/6, `ClockArchitectureTest` 3/3, `ArchitectureTest` 5/5) | ✅ 164/164 |
| `:modules:ai-gateway:check` (gồm `GatewayToggleTest` 2/2, `GatewayIntegrationTest` 1/1, `detekt`, `ktlintCheck`) | ✅ 29/29 |
| `:modules:srs:test` / `:modules:learner:test` | ✅ 1/1 · 7/7 |
| JaCoCo domain `srs` / `learner` | ✅ 96/96 (100%) · 26/26 (100%) |
| Web Vitest / ESLint / TypeScript (kiểm tra nhanh không ảnh hưởng) | ✅ 271/271 (38 file) · Pass |
| iOS `strings.py --check` | ✅ Pass |
| `tests/fsrs/vectors.json` SHA-256 | ✅ `cb0a91c4a9458801a2cee1b111020df99b36d050bbd187b78a924b33ecf53f6e` |

**Lưu ý phạm vi:** `apps/web` và `apps/ios` không đổi so với lần hồi quy đầy đủ sau AC2 (Playwright **24/24** và `.github/scripts/ios-ci.sh`: unit **131/131**, UI **5/5**, build Release sạch auth giả). Lệnh `./gradlew build :modules:srs:jacocoTestReport :modules:learner:jacocoTestReport --continue` đã đạt `:app:check`/`:app:build` và JaCoCo; sau khi bổ sung `ApplicationConversionService` vào `GatewayToggleTest`, `:modules:ai-gateway:check` đạt **29/29**.

**Tiến độ story:** AC3 🟢 · AC1 🟢 · AC2 🟢 · AC4 🟢 (hoàn tất 4/4 AC của EUALC-32).
