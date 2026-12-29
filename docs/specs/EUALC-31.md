# EUALC-31 · Deck và thẻ từ vựng

[US-VOC-01](https://tanh11704.atlassian.net/browse/EUALC-31) · Phương án A được duyệt ngày 29/12/2026. Duyệt Red riêng cho AC1 và AC2.

## Quyền sở hữu dữ liệu

[Database Design §2.2](https://tanh11704.atlassian.net/wiki/spaces/ENGLISH/pages/131106) gom các bảng vào vocab. Theo [ADR-001](../adr/ADR-001-modular-monolith.md), áp dụng điều chỉnh sau trước khi tạo migration và ghi khác biệt này trong PR.

- vocabulary sở hữu vocab.deck, vocab.vocabulary_item và vocab.card. Giữ FK nội bộ deck → item → card, duy nhất theo (item_id, card_type). Chủ sở hữu lấy từ JWT. Lọc theo chủ sở hữu ở mọi thao tác. Không ghi nội dung học vào log.
- srs sở hữu srs.card_state. card_id là khóa chính và tham chiếu logic, không FK sang vocab. Khởi tạo NEW qua srs.api trong cùng transaction tạo card. Sửa nội dung giữ nguyên card_id và state. EUALC-32 phụ trách scheduler và vector, không thay đổi thuật toán hay tham số ở đây.

## AC1

Web và iOS dùng [OpenAPI](../../api/API_SPEC.yaml). Tạo thẻ thủ công mặc định MEANING. Lưu front/back trên card, lemma, kind và dữ liệu bổ trợ trên item (origin MANUAL). example ánh xạ vào examples, commonMistake vào common_mistake. Bắt buộc front, back, lemma, kind. Không trả dữ liệu người khác, phản hồi 404 giống tài nguyên không tồn tại.

### Thiết kế lưu thẻ thủ công

Khi không chỉ định loại thẻ, POST tạo một item và một thẻ MEANING trong cùng transaction. vocab.vocabulary_item tham chiếu deck theo (deck_id, user_id), vocab.card tham chiếu item theo (item_id, user_id). front, back và common_mistake là JSONB dạng đối tượng có khóa text. examples là mảng JSON chứa tối đa một chuỗi cho API hiện tại. collocations là text[].

Giữ duy nhất (user_id, lemma, sense_key, kind) trên các item chưa xóa. Khi trùng trả 409 VOCABULARY_DUPLICATE_ITEM. Xóa mềm deck ẩn các item, xóa thẻ cuối ẩn item để có thể tạo lại. PUT thay thế nội dung, giữ nguyên id và itemId. Các lệnh ghi thẻ khóa dòng deck của chủ sở hữu để tránh ghi đồng thời với xóa deck.

## AC2

Người học chọn loại thẻ. MEANING, CLOZE, LISTENING và SPEAKING cùng item có state độc lập. CLOZE cần ngữ cảnh. LISTENING thiếu âm thanh chưa thể luyện. Không tính thành thạo khi tạo thẻ.

Trong contract AC2, POST /api/v1/decks/{deckId}/cards nhận cardTypes tùy chọn gồm 1–4 loại khác nhau. Nếu chọn rõ, không thêm MEANING ngoài lựa chọn. POST vẫn trả một Card như AC1, lấy loại đầu tiên theo thứ tự yêu cầu. Dùng GET danh sách thẻ và lọc itemId để đọc nhóm. Không truyền cardTypes khi PUT. Khi chọn CLOZE mà thiếu example, từ chối cả yêu cầu với 400 INVALID_REQUEST.

### Lưu trạng thái ban đầu

Theo [Database Design §2.2](https://tanh11704.atlassian.net/wiki/spaces/ENGLISH/pages/131106) và [FSRS Spec](https://tanh11704.atlassian.net/wiki/spaces/ENGLISH/pages/66030), mỗi hàng srs.card_state có card_id làm khóa chính, user_id từ chủ bộ thẻ, state NEW, reps và lapses bằng 0. due khởi tạo bằng thời điểm tạo UTC. difficulty, stability và last_review để null. scheduler_version dùng nhãn FSRS-5@default theo ADR-008. Không tính khoảng ôn hoặc thay đổi tham số. PUT không khởi tạo lại trạng thái.

Theo nhận xét english-teacher, dùng tình huống gọi nước cho A0–A1. Mặt hỏi không lộ đáp án. Chấp nhận cả “Water, please” và “Can I have some water?” khi đánh giá thủ công mục đích giao tiếp.

## Nhật ký TDD · AC1 · 29/12/2026

Trước khi đổi contract, LearnerProfileIT và ContractRulesTest đạt 18/18 sau khi trỏ Docker về OrbStack. Kotlin contract compile, web gen:api và tsc --noEmit, iOS Simulator build đều thành công sau khi đổi contract.

Chạy cả lớp DeckCrudContractTest và chạy riêng từng phương thức bằng lệnh sau với tên test tương ứng.

```sh
export DOCKER_HOST="$(docker context inspect --format '{{.Endpoints.docker.Host}}')"
export TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE=/var/run/docker.sock
mise exec -- ./gradlew :app:test --tests "*DeckCrudContractTest.$testName"
```

| Test | Bước thất bại | Mong đợi | Thực tế |
|---|---|---|---|
| newLearnerHasEmptyDeckList | GET /api/v1/decks | 200 | 404 |
| rejectsBlankDeckName | POST tên trắng | 400 | 404 |
| ownerCanRenameAndDeleteDeck | POST tạo deck | 201 | 404 |
| savesAndReadsCardWithOptionalMemoryHook | POST tạo deck | 201 | 404 |

Cả bốn lần đều ghi nhận NoResourceFoundException tại /api/v1/decks. Chưa có handler. Hai test cuối chưa thực hiện được các bước sau tạo deck. Cần kiểm tra lại từng hành vi còn lại khi có deck. Chưa chạy Green hoặc Refactor.

### Green Deck và Red Card

Tách tag Deck và Card để sinh hai interface độc lập. Giữ nguyên operationId và đường dẫn. Đã sinh lại Kotlin, TypeScript và build iOS Simulator. Flyway tạo vocab.deck trên PostgreSQL Testcontainers. Không đổi scheduler.

- Green — newLearnerHasEmptyDeckList, rejectsBlankDeckName, ownerCanRenameAndDeleteDeck đều qua sau khi thêm DeckController, DeckService và JooqDeckRepository. Lần chạy lại bốn test gốc chỉ còn savesAndReadsCardWithOptionalMemoryHook thất bại tại POST cards sau khi tạo deck thành công (201).
- Refactor — dùng chung điều kiện lọc chủ sở hữu và xóa mềm trong repository. Kiểm tra hồi quy thêm anotherLearnerCannotReadOrChangeDeck, tổng cộng 4/4 test HTTP Deck đạt. DeckTest đạt 2/2. Chưa có công cụ đo coverage domain.
- Red — chạy lớp DeckCrudContractTest cùng kiểm tra kiến trúc và LearnerProfileIT bằng lệnh dưới đây. 51/60 đạt. Tám ca Card bên dưới thất bại tại /api/v1/decks/{deckId}/cards và C4 thiếu controller cho CardApi.

```sh
mise exec -- ./gradlew :modules:vocabulary:test :modules:vocabulary:detekt :modules:vocabulary:ktlintCheck
mise exec -- ./gradlew :app:test --tests '*DeckCrudContractTest' --tests '*ArchitectureTest' --tests '*architecture.*' --tests '*LearnerProfileIT'
```

| Test Card | Kỳ vọng | Thực tế |
|---|---|---|
| newDeckHasEmptyCardList | GET 200 và mảng rỗng | 404 |
| savesAndReadsCardWithOptionalMemoryHook | POST 201 | 404 |
| createsCardWithoutMemoryHookThenUpdatesAndDeletesIt | POST 201 | 404 |
| rejectsMissingCardField · front | POST 400 | 404 |
| rejectsMissingCardField · back | POST 400 | 404 |
| rejectsMissingCardField · lemma | POST 400 | 404 |
| rejectsMissingCardField · kind | POST 400 | 404 |
| anotherLearnerCannotAddCardToDeck | 404 VOCABULARY_NOT_FOUND | 404 INVALID_REQUEST |

Không có handler Card. Chưa kiểm chứng được đọc chi tiết, cập nhật và xóa thẻ sau bước tạo. Chờ duyệt Red Card trước khi hiện thực.

Hồi quy bằng `mise exec -- ./gradlew :app:test :app:ktlintCheck :app:detekt --continue` chạy 132 test, 123 đạt, 9 thất bại đúng các ca Card và C4 nêu trên. ktlintCheck và detekt đạt.

### Green Card và hồi quy

Sau khi duyệt Red, chạy lại DeckCrudContractTest và ContractRulesTest, tái hiện 8 lỗi Card và 1 lỗi C4 trên 17 test. Đã triển khai CardApi, CardService, JooqCardRepository và migration V202612290002. OpenAPI giữ kind bắt buộc và enum, bỏ pattern dư trên enum để tránh UnexpectedTypeException. Đã sinh lại Kotlin, TypeScript và build iOS Simulator.

- Green — chạy lại `mise exec -- ./gradlew :app:test --tests '*DeckCrudContractTest' --tests '*ContractRulesTest'` đạt 17/17. Cả 8 ca Card trong bảng Red đều đạt. Hai luồng tạo thẻ đã đi qua bước đọc lại, luồng không có memory hook kiểm tra cả PUT, DELETE và 404 sau xóa. C4 xác nhận CardApi có đúng một controller.
- Refactor — tách ánh xạ JSONB và bản ghi jOOQ sang CardRecordMapper, dùng chung hàm lấy chủ sở hữu và sinh UUIDv7 cho Deck và Card. Bổ sung hồi quy cardIsScopedToOwnerAndDeck và duplicateItemConflictsUntilOriginalDeckIsDeleted.
- Chạy lại lệnh hồi quy phía trên với :app:detekt và :app:ktlintCheck. 62/62 test app đạt, gồm 14 test Deck/Card, 35 kiểm tra kiến trúc và 13 test hồ sơ. 4/4 unit test vocabulary đạt. Detekt và ktlintCheck đều đạt.

### Kiểm tra cuối Green AC1 backend

- `mise exec -- ./gradlew build` thành công. Riêng :app:test đạt 134/134, không skip. 35 kiểm tra kiến trúc bao gồm ArchUnit, Konsist và Spring Modulith đều đạt.
- Chạy lại :modules:vocabulary:test với Java agent JaCoCo 0.8.14 có sẵn trong IntelliJ qua init script tạm bên ngoài repo. Đo package com.englishunlocked.vocabulary.domain trên các class Kotlin đã biên dịch, không loại thêm class. Đạt 37/40 dòng (92,5%), 8/8 nhánh. Chưa cấu hình đo tự động trên CI.
- Web gen:api và tsc --noEmit đạt, iOS Simulator build thành công. Chưa triển khai màn hình hoặc AC2.

### Red AC2 · sinh thẻ và lưu trạng thái

Chạy trước và sau khi cập nhật OpenAPI bằng `mise exec -- ./gradlew :app:test --tests '*DeckCrudContractTest' --tests '*ContractRulesTest'`. Cả hai lần đều đạt 19/19. Đã sinh lại Kotlin và TypeScript, chạy tsc --noEmit và build iOS Simulator. Detekt và ktlintCheck của app đạt.

[Test AC2](../../backend/app/src/test/kotlin/com/englishunlocked/srs/CardGenerationTest.kt) chạy với PostgreSQL Testcontainers. Test tích hợp SRS chỉ gọi vocabulary qua HTTP. Fixture SRS chỉ dùng dữ liệu test để mô phỏng tiến độ, không gọi scheduler.

```sh
mise exec -- ./gradlew :app:test --tests '*CardGenerationTest' :app:detekt :app:ktlintCheck --continue
mise exec -- ./gradlew :app:test --tests "*CardGenerationTest.$method"
```

| Phương thức | Kỳ vọng | Kết quả Red |
|---|---|---|
| createsFourDistinctCardsForOneItem | 4 loại, 4 id, cùng itemId | GET chỉ trả MEANING |
| createsOnlySelectedTypesWithoutImplicitMeaning | LISTENING và SPEAKING | GET chỉ trả MEANING |
| clozeWithoutContextRejectsEntireRequest | 400, không tạo thẻ | POST trả 201 |
| defaultMeaningGetsNewState | MEANING có state NEW, reps và lapses bằng 0 | Tạo thẻ thành công nhưng thiếu bảng srs.card_state |
| siblingStatesAreIndependent | Thay đổi tiến độ CLOZE, ba thẻ kia vẫn NEW | Chỉ có 1/4 thẻ trước bước thay đổi |
| editingContentPreservesProgressAndIdentity | PUT giữ id, itemId và tiến độ | Thiếu bảng srs.card_state trước bước tạo tiến độ mẫu |

Cả lớp có 6/6 test thất bại. Đã chạy riêng từng phương thức và tái hiện đúng kết quả trong bảng. Chưa có bằng chứng trực tiếp về cách ly tiến độ hoặc bảo toàn tiến độ sau PUT. Cần chạy lại khi đã sinh đủ thẻ và có nơi lưu trạng thái. Không có tests/fsrs/vectors.json của EUALC-32. Không sửa thuật toán hoặc tham số FSRS, không bỏ qua kiểm tra vector khi triển khai FSRS.

### Green AC2 · EUALC-31

Trước khi sửa, chạy `mise exec -- ./gradlew :app:test --tests '*CardGenerationTest'` tái hiện 6/6 lỗi. Sau khi triển khai, chạy lại lớp này cùng :app:detekt và :app:ktlintCheck đạt 6/6.

| Ca Red | Bằng chứng Green |
|---|---|
| createsFourDistinctCardsForOneItem | Đọc lại bốn loại, bốn ID khác nhau cùng itemId |
| createsOnlySelectedTypesWithoutImplicitMeaning | Chỉ LISTENING và SPEAKING |
| clozeWithoutContextRejectsEntireRequest | 400 INVALID_REQUEST, danh sách vẫn rỗng |
| defaultMeaningGetsNewState | MEANING có trạng thái NEW, 0 reps và 0 lapses |
| siblingStatesAreIndependent | Fixture đặt CLOZE thành LEARNING với 1 rep, ba thẻ khác vẫn NEW với 0 reps |
| editingContentPreservesProgressAndIdentity | PUT đổi câu ví dụ, giữ ID, itemId và tiến độ mẫu |

OpenAPI sinh List cho cardTypes để giữ thứ tự và phát hiện loại trùng trước khi ghi. Set sinh từ uniqueItems làm mất thông tin trùng. Domain từ chối lặp bằng 400. Đã sinh lại client web, chạy tsc --noEmit và build iOS Simulator.

Kiểm tra bổ sung editingMeaningCannotRemoveSharedClozeContext tái hiện PUT trả 200 thay vì 400. Đã bảo vệ câu ví dụ chung trên mọi thẻ của item khi còn CLOZE. Ca rejectsRepeatedTypesAndPreservesRequestedOrder xác nhận 400 khi lặp và đúng thứ tự khi chọn SPEAKING trước MEANING. Chuyển khóa dòng deck sang JooqDeckRepository để kiểm tra chủ sở hữu và khóa trong một truy vấn.

JaCoCo 0.8.14 chạy ngoài repo trên :modules:vocabulary:test đo domain đạt 45/49 dòng (91,8%) và 19/20 nhánh (95%). Trạng thái SRS được kiểm tra tích hợp ở :app:test với PostgreSQL Testcontainers. :modules:srs:test báo NO-SOURCE. Chưa có vector EUALC-32, chưa kiểm thử scheduler hoặc thay đổi thuật toán, tham số FSRS.

Hồi quy cuối bằng `mise exec -- ./gradlew build --continue` thành công. :app:test đạt 142/142, không bỏ qua test, gồm 8 ca AC2, 14 ca AC1 và 35 kiểm tra kiến trúc (ArchUnit, Konsist, Spring Modulith). :modules:vocabulary:test đạt 6/6. Detekt và ktlintCheck đạt.
