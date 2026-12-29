# SRS · khởi tạo trạng thái thẻ

Trong [EUALC-31](../../../docs/specs/EUALC-31.md), vocabulary gọi [CardStateInitializer](src/main/kotlin/com/englishunlocked/srs/api/CardStateInitializer.kt) một lần với các card ID mới, ID chủ sở hữu và thời điểm tạo UTC. Lệnh bắt buộc chạy trong transaction tạo thẻ. Lỗi ghi trạng thái sẽ rollback cả nhóm.

SRS sở hữu `srs.card_state`. Mỗi card ID là một khóa chính, không có FK sang vocab. Thẻ mới có state NEW, reps và lapses bằng 0. Lệnh sửa nội dung không gọi lại initializer. Module không gọi AI hoặc tính lịch ôn.

Chạy kiểm tra tích hợp với PostgreSQL Testcontainers từ thư mục gốc bằng `mise exec -- ./gradlew :app:test --tests '*CardGenerationTest'`. [CardGenerationTest](../../app/src/test/kotlin/com/englishunlocked/srs/CardGenerationTest.kt) kiểm tra trạng thái riêng của từng thẻ và bảo toàn tiến độ khi sửa nội dung. Kiểm thử thuật toán bằng vector chung thuộc EUALC-32.
