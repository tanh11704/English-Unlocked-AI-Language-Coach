# Vocabulary · EUALC-31

Module quản lý bộ thẻ cá nhân theo [đặc tả EUALC-31](../../../docs/specs/EUALC-31.md) và [OpenAPI](../../../api/API_SPEC.yaml).

DeckController triển khai DeckApi, lấy chủ sở hữu từ JWT. DeckService kiểm tra tài khoản qua IdentityQueries và mở transaction. JooqDeckRepository lọc user_id và deleted_at ở cả truy vấn lẫn lệnh ghi. Bộ thẻ đã xóa hoặc của người khác trả cùng lỗi VOCABULARY_NOT_FOUND. Tên bộ thẻ không được để trống.

CardController triển khai CardApi dưới `/api/v1/decks/{deckId}/cards`. CardService xác thực deck trước khi đọc và khóa dòng deck trước khi ghi. POST tạo một VocabularyItem và một thẻ cho mỗi loại được chọn trong cardTypes. Bỏ qua cardTypes để chỉ tạo MEANING. Các lựa chọn hợp lệ gồm MEANING, CLOZE, LISTENING và SPEAKING. POST trả thẻ đầu tiên theo thứ tự yêu cầu. Dùng listCards và itemId để tìm các thẻ cùng mục từ. Từ chối danh sách rỗng, loại lặp và CLOZE thiếu câu ví dụ. PUT giữ nguyên id và itemId. Một mục từ trùng lemma, sense_key và kind của cùng người dùng trả 409 VOCABULARY_DUPLICATE_ITEM. Xóa mềm bộ thẻ hoặc thẻ cuối giải phóng khóa duy nhất của mục từ.

Flyway tạo vocab.deck, vocab.vocabulary_item và vocab.card. Gradle sinh jOOQ từ PostgreSQL 16 qua Testcontainers. Module không đọc bảng của identity hay srs. Module gọi [srs.api](../srs/README.md) để tạo trạng thái NEW trong cùng transaction. Không được xóa câu ví dụ dùng chung khi mục từ còn thẻ CLOZE. Các thẻ ban đầu dùng chung nội dung front/back do người học nhập. Phần trình bày câu hỏi theo kỹ năng và phát audio nằm ngoài API tạo thẻ.

Từ thư mục gốc, chạy với Docker đang hoạt động.

```sh
mise exec -- ./gradlew :modules:vocabulary:test :modules:vocabulary:detekt :modules:vocabulary:ktlintCheck
mise exec -- ./gradlew :app:test --tests '*DeckCrudContractTest' --tests '*CardGenerationTest'
```

## EUALC-32 · Ôn thẻ

[ReviewController](src/main/kotlin/com/englishunlocked/vocabulary/presentation/ReviewController.kt) triển khai ReviewApi. GET /api/v1/reviews/due ghép các khoảng dự kiến từ [srs.api](../srs/README.md) với nội dung thẻ đang hoạt động theo thứ tự đến hạn. Thẻ LISTENING chưa có audio nên không được đưa vào phiên. Màn hình hiển thị mặt trước để tự nhớ, sau đó mới hiện mặt sau và các mức Again, Hard, Good, Easy.

POST /api/v1/reviews lấy chủ sở hữu từ JWT, kiểm tra tài khoản và khóa đọc thẻ, mục từ, bộ thẻ trước khi gọi scheduler. Thẻ bị xóa hoặc thuộc tài khoản khác trả cùng mã SRS_CARD_NOT_FOUND. Xem [đặc tả và bằng chứng kiểm thử](../../../docs/specs/EUALC-32.md).
