# SRS · khởi tạo trạng thái thẻ và tính lịch FSRS-5

Trong [EUALC-31](../../../docs/specs/EUALC-31.md), vocabulary gọi [CardStateInitializer](src/main/kotlin/com/englishunlocked/srs/api/CardStateInitializer.kt) một lần với các card ID mới, ID chủ sở hữu và thời điểm tạo UTC. Lệnh bắt buộc chạy trong transaction tạo thẻ. Lỗi ghi trạng thái sẽ rollback cả nhóm.

SRS sở hữu `srs.card_state`. Mỗi card ID là một khóa chính, không có FK sang vocab. Thẻ mới có state NEW, reps và lapses bằng 0. Lệnh sửa nội dung không gọi lại initializer. Khởi tạo không gọi AI hoặc tính lịch ôn.

Chạy kiểm tra tích hợp với PostgreSQL Testcontainers từ thư mục gốc bằng `mise exec -- ./gradlew :app:test --tests '*CardGenerationTest'`. [CardGenerationTest](../../app/src/test/kotlin/com/englishunlocked/srs/CardGenerationTest.kt) kiểm tra trạng thái riêng của từng thẻ và bảo toàn tiến độ khi sửa nội dung.

## EUALC-32 · AC3

[FsrsCard.review](src/main/kotlin/com/englishunlocked/srs/domain/FsrsCard.kt) nhận rating, thời điểm UTC, retention và mẫu ngẫu nhiên `draw` trong [0, 1) cho fuzz. Hàm trả về R ngay trước lượt ôn và một thẻ mới chứa D, S, state, step, lastReview và due. Hàm không đọc đồng hồ, ghi DB hay gọi AI. Khi tính lại cùng lượt ôn, giữ nguyên thời điểm và draw.

[Kotlin](src/main/kotlin/com/englishunlocked/srs/domain/Fsrs5.kt) và [Swift](../../../apps/ios/EnglishUnlocked/Features/Review/Domain/FsrsCard.swift) dùng trọng số mặc định của py-fsrs 5.1.3 theo [ADR-008](../../../docs/adr/ADR-008-fsrs-kotlin-swift.md). Xem [bộ vector chung](../../../tests/fsrs/README.md) và [giấy phép MIT](../../../tests/fsrs/LICENSE-py-fsrs). Engine Swift chưa bao gồm lưu và đồng bộ lượt ôn offline.

Từ gốc dự án, chạy lệnh sau để kiểm tra vector Kotlin và ngưỡng 80% dòng mã domain. PostgreSQL Testcontainers cần Docker cho bước sinh jOOQ.

```sh
mise exec -- ./gradlew :modules:srs:test --tests '*FsrsVectorTest' :modules:srs:jacocoTestReport :modules:srs:jacocoTestCoverageVerification
```

Trên iOS, chạy `EnglishUnlockedTests/FsrsVectorTests` trong scheme EnglishUnlocked. Xcode chỉ đóng gói vector vào test target.

## EUALC-32 · AC1

[ReviewScheduler](src/main/kotlin/com/englishunlocked/srs/api/ReviewScheduler.kt) là API nội bộ cho [vocabulary](../vocabulary/README.md). Hàm due chỉ đọc. Nó lấy các trạng thái đến hạn theo chủ sở hữu và trả bốn khoảng ôn theo giây. Mẫu fuzz lấy từ ID thẻ và số lần ôn để giữ preview ổn định khi tải lại. Mục tiêu ghi nhớ hiện tại là 90%.

Khi submit, [ScheduleReviews](src/main/kotlin/com/englishunlocked/srs/application/ScheduleReviews.kt) khóa dòng trạng thái theo chủ sở hữu và ID thẻ trước khi kiểm tra clientReviewId. Gửi lại cùng thao tác trả về kết quả đã lưu, kể cả khi thẻ đã có lượt ôn sau đó. Dùng lại ID cho nội dung khác trả 409. Hàng ôn chỉ hiển thị thẻ đến hạn. Lệnh ghi cho phép người học tự ôn sớm.

[Migration](../../app/src/main/resources/db/migration/V202612300001__srs_review.sql) lưu bước học trên card_state và thêm review_log. Cùng một transaction ghi snapshot kết quả và cập nhật lịch, reps, lapses. Timestamp dùng UTC đến microsecond. Chỉ tăng lapses khi REVIEW chuyển sang RELEARNING. Không ghi câu trả lời hoặc nội dung thẻ vào review_log.

Chạy kiểm tra PostgreSQL với `mise exec -- ./gradlew :app:test --tests '*ReviewIntegrationTest'`.

## EUALC-32 · AC2

[ScheduleReviews](src/main/kotlin/com/englishunlocked/srs/application/ScheduleReviews.kt) đọc mục tiêu ghi nhớ của người học qua `learner.api.ReviewSettingsQueries` (mặc định 90% khi chưa lưu) cho cả `due` (preview) và `submit` (lượt ôn mới). Với `submit`, hệ thống kiểm tra và trả về snapshot cũ theo `clientReviewId` trước khi đọc mục tiêu ghi nhớ để replay luôn trả đúng kết quả đã lưu dù retention vừa thay đổi. Không thay đổi trọng số FSRS, fixture vector hay các lịch đã lưu trước đó.

Chạy kiểm tra PostgreSQL với `mise exec -- ./gradlew :app:test --tests '*ReviewSettingsTest'`.
