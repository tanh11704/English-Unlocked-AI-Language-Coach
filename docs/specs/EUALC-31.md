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

### Red giao diện AC1 · tab Học

Trước khi thêm test, 50 test Vitest của BFF và trang Cá nhân cùng 2 test LearnerDraftTests trên iPhone 18 Pro (iOS 27.2) đều đạt. Dự kiến mở bộ thẻ từ tab Học hiện có, dùng từ water và nghĩa nước làm ví dụ A0–A1. Khi tạo nhanh thẻ từ đơn, đề xuất điền lemma theo mặt trước và mặc định WORD.

- [Test trang Học](../../apps/web/src/app/%28shell%29/learn/page.test.tsx) chưa tìm thấy nút Tạo bộ thẻ. Ca tạo thẻ nghĩa chưa tìm thấy bộ Đồ uống từ phản hồi giả lập, chưa tới bước lưu.
- [Test BFF](../../apps/web/src/app/bff/%5B...path%5D/decks.test.ts) nhận 404 thay vì 200 cho GET danh sách bộ thẻ và GET danh sách thẻ trong bộ. Cần giữ giới hạn đường dẫn, method, kiểm tra Origin và phiên qua cookie httpOnly.
- Chạy riêng từng ca Vitest bằng bộ lọc -t cho cùng kết quả. TypeScript và ESLint đạt.

```sh
mise exec -- pnpm --dir apps/web exec vitest run 'src/app/(shell)/learn/page.test.tsx' 'src/app/bff/[...path]/decks.test.ts'
```

- [XCUITest](../../apps/ios/EnglishUnlocked/EnglishUnlockedUITests/VocabularyUITests.swift) chạy trên target EnglishUnlockedUITests mới bằng Debug với tài khoản thử. Lần đầu runner ngắt kết nối trước khi chạy, không tính Red. Trên simulator riêng, testCreateDeckFromLearn đăng nhập, chạm Học và thất bại khi không tìm được nút Tạo bộ thẻ. Chưa tới bước nhập tên và lưu.
- Lệnh chạy lại từ apps/ios/EnglishUnlocked với SIMULATOR_ID lấy từ -showdestinations.

```sh
xcodebuild test -project EnglishUnlocked.xcodeproj -scheme EnglishUnlocked -derivedDataPath build/DerivedData -skipPackagePluginValidation -destination "platform=iOS Simulator,id=$SIMULATOR_ID" -only-testing:EnglishUnlockedUITests/VocabularyUITests CODE_SIGN_IDENTITY=- DEVELOPMENT_TEAM=""
```

### Green và hồi quy giao diện AC1

Sau khi duyệt Red, tab Học trên web và iOS cho phép xem, tạo, sửa và xác nhận xóa bộ thẻ hoặc thẻ. Khi tạo nhanh, điền mặt trước và mặt sau. Nếu bỏ trống từ gốc, dùng mặt trước làm lemma. Mặc định WORD và MEANING. Người học có thể bổ sung ví dụ, IPA và các trường mở rộng. Chọn nhiều loại thẻ cho cùng một item thuộc AC2 giao diện.

- Web dùng client OpenAPI qua BFF. BFF kiểm tra phương thức và UUID, giữ cơ chế xác thực, kiểm tra Origin và xử lý phiên hiện có. [Playwright](../../apps/web/e2e/vocabulary.spec.ts) giả lập phản hồi tại BFF ở 375 và 1280 px. Đăng nhập, vào Học, thử tải lại, tạo và đổi tên bộ thẻ, thêm water, thử lưu lại khi mất mạng, kiểm tra ví dụ, sửa nghĩa rồi xóa thẻ và bộ thẻ.
- iOS dùng client OpenAPI với AuthSession và middleware SessionAuthorization dùng chung với Learner. Debug dùng đăng nhập giả và lưu bộ thẻ trong bộ nhớ của tiến trình. Trong Học, chạm tên bộ để xem thẻ, vuốt hàng hoặc nhấn giữ để sửa và xóa. XCUITest tạo bộ thẻ đạt trên iPhone 18 Pro. [Unit test](../../apps/ios/EnglishUnlocked/EnglishUnlockedTests/VocabularyDraftTests.swift) kiểm tra dữ liệu bắt buộc, mặc định và giữ chi tiết khi sửa.
- Chưa kiểm tra với backend thật từ hai giao diện, VoiceOver, Dynamic Type hoặc mất mạng trên thiết bị iOS. Tính năng không yêu cầu micro.

Lệnh kiểm tra từ thư mục gốc

```sh
mise exec -- pnpm --dir apps/web gen:api
mise exec -- pnpm --dir apps/web exec tsc --noEmit
mise exec -- pnpm --dir apps/web lint
mise exec -- pnpm --dir apps/web test
mise exec -- pnpm --dir apps/web test:e2e --workers=1
python3 apps/ios/scripts/strings.py --check
SIMULATOR_ID=1508CB77-A39F-4230-A9F0-9A60F1FD8843 .github/scripts/ios-ci.sh
mise exec -- ./gradlew :app:test --tests 'com.englishunlocked.ArchitectureTest' --tests 'com.englishunlocked.architecture.*' --rerun
```

Kiểm tra kiến trúc đạt 35/35, không bỏ qua ca nào. Bản web dev chạy Playwright với cùng stub và thay lệnh build/start bằng pnpm run dev, đạt 2/2 ca từ vựng, gồm cả trạng thái tải và thử lại.

Web đạt 257/257 Vitest và 18/18 Playwright production. TypeScript, ESLint và kiểm tra đồng bộ bản dịch đều đạt. iOS CI đạt 126/126 unit test và 1/1 XCUITest. Release build thành công, không tìm thấy dấu hiệu auth giả khi đối chiếu với Debug. Không thay đổi contract hay schema dữ liệu.

### Red giao diện AC2 · Web và iOS

Đã đối chiếu [EUALC-31](https://tanh11704.atlassian.net/browse/EUALC-31), [US-VOC-01](https://tanh11704.atlassian.net/wiki/spaces/ENGLISH/pages/65961) và CardInput trong OpenAPI. Giao diện chọn nhiều loại trong một lần tạo. Kiểm tra state FSRS độc lập thuộc CardGenerationTest ở backend, không suy ra từ số hàng trên màn hình.

Trước khi thêm test, 2/2 ca trang Học trên web và testCreateDeckFromLearn trên iPhone 18 Pro đạt. Chạy riêng từng ca [Vitest](../../apps/web/src/app/%28shell%29/learn/page.test.tsx) với bộ lọc dưới đây. TypeScript và ESLint đạt.

```sh
for name in 'AC2 chỉ' 'AC2 tạo' 'AC2 chặn' 'AC2 báo'; do
  mise exec -- pnpm --dir apps/web exec vitest run 'src/app/(shell)/learn/page.test.tsx' -t "$name"
done
```

| Ca web | Kỳ vọng | Lỗi Red |
|---|---|---|
| AC2 chỉ gửi các loại đã chọn theo thứ tự, không tự thêm nghĩa | Bỏ Nghĩa từ, gửi SPEAKING rồi LISTENING | Không tìm thấy checkbox Nghĩa từ |
| AC2 tạo bốn loại bằng một POST và tải lại cả nhóm | Gửi đủ 4 loại và câu ví dụ, hiển thị 4 hàng từ GET | Không tìm thấy checkbox Điền từ |
| AC2 chặn lưu cả nhóm khi chọn Điền từ mà thiếu câu ví dụ | Nhắc nhập câu ví dụ, giữ dữ liệu và không POST | Không tìm thấy checkbox Điền từ |
| AC2 báo thẻ Nghe chưa có âm thanh khi mở bộ thẻ | Hiển thị tình trạng thiếu âm thanh | Đã thấy Nghe nhưng thiếu thông báo chưa có âm thanh |

[XCUITest AC2](../../apps/ios/EnglishUnlocked/EnglishUnlockedUITests/CardTypesUITests.swift) dùng bản Debug, tạo bộ Drinks rồi vào Thêm thẻ. Chạy từ thư mục gốc bằng zsh, dùng simulator iPhone 18 Pro đã chọn.

```sh
export DEVELOPER_DIR="$(python3 .github/scripts/select_xcode.py)"
cd apps/ios/EnglishUnlocked
options=(-project EnglishUnlocked.xcodeproj -scheme EnglishUnlocked -derivedDataPath build/DerivedData
  -skipPackagePluginValidation -destination 'platform=iOS Simulator,id=1508CB77-A39F-4230-A9F0-9A60F1FD8843'
  -parallel-testing-enabled NO CODE_SIGN_IDENTITY=- DEVELOPMENT_TEAM="")
xcodebuild build-for-testing "${options[@]}"
for method in testCreateOnlyListeningAndSpeaking testClozeNeedsExampleBeforeSavingGroup; do
  xcodebuild test-without-building "${options[@]}" -only-testing:EnglishUnlockedUITests/CardTypesUITests/$method
done
```

- Build test thành công. testCreateOnlyListeningAndSpeaking kỳ vọng bỏ Nghĩa từ và chỉ thấy hai thẻ Nghe và Nói sau khi lưu. Test mở được biểu mẫu nhưng thất bại tại dòng 53 vì không tìm thấy switch Nghĩa từ.
- testClozeNeedsExampleBeforeSavingGroup kỳ vọng giữ biểu mẫu và nhắc bổ sung câu ví dụ. Test thất bại tại dòng 72 vì không tìm thấy switch Điền từ.
- Mỗi lần chạy ghi nhận một lỗi assertion, không có lỗi bất ngờ. Sau khi XCTest ghi kết quả, bước thu thập chẩn đoán của Xcode báo không tìm thấy simctl (mã 72). Không dùng lỗi công cụ làm bằng chứng Red.
- Các ca cần chọn loại chưa tới bước lưu. Chưa xác minh payload, kết quả sau lưu hoặc validation trên giao diện. Dừng trước Green AC2.

### Green và hồi quy giao diện AC2

Sau duyệt Red, biểu mẫu thêm thẻ mặc định chọn Nghĩa từ. Người học có thể bỏ chọn loại này, chọn từ một đến bốn loại và nhập câu ví dụ nếu có Điền từ. POST gửi một danh sách cardTypes theo thứ tự chọn. Sau khi lưu, tải lại danh sách để hiển thị từng thẻ. Khi sửa, không gửi cardTypes và giữ câu ví dụ nếu cùng itemId còn thẻ Điền từ. Thẻ Nghe hiển thị thông báo chưa có âm thanh vì contract hiện tại chưa cung cấp audio. Không gọi AI hoặc thay đổi FSRS.

- Web chạy riêng bốn bộ lọc Red ở trên, mỗi lần đạt 1/1. Chạy cả page.test.tsx đạt 6/6. Đã kiểm tra thứ tự SPEAKING rồi LISTENING, không tự thêm MEANING, một POST cho bốn loại, kiểm tra câu ví dụ trước khi gửi và thông báo thiếu âm thanh.
- [Playwright](../../apps/web/e2e/vocabulary.spec.ts) dùng phản hồi giả lập tại BFF. Ca mới kiểm tra chọn nhiều loại, chặn lưu nếu thiếu câu ví dụ khi tạo và sửa, xác nhận PUT bỏ cardTypes. Bản dev đạt 3/3 ca từ vựng với cấu hình tạm dùng pnpm run dev. Bản production đạt 19/19. Vitest đạt 261/261, TypeScript, ESLint và đồng bộ bản dịch đạt.
- Chạy lại kiểm tra kiến trúc bằng --rerun, đạt 35/35, không bỏ qua ca nào. Không sửa OpenAPI, backend hoặc schema dữ liệu.

```sh
mise exec -- pnpm --dir apps/web gen:api
mise exec -- pnpm --dir apps/web exec tsc --noEmit
mise exec -- pnpm --dir apps/web lint
mise exec -- pnpm --dir apps/web test
mise exec -- pnpm --dir apps/web test:e2e --workers=1
mise exec -- ./gradlew :app:test --tests 'com.englishunlocked.ArchitectureTest' --tests 'com.englishunlocked.architecture.*' --rerun
python3 apps/ios/scripts/strings.py --check
SIMULATOR_ID=1508CB77-A39F-4230-A9F0-9A60F1FD8843 .github/scripts/ios-ci.sh
```

iOS CI lần đầu mất tiêu điểm bàn phím khi nhập tên bộ trong một ca, ca còn lại không tìm thấy hàng Nghe sau khi lưu. Đã tách vùng chạm công tắc và nhãn, gộp nội dung từng hàng cho hỗ trợ tiếp cận, tắt tự sửa khi nhập và kiểm tra câu ví dụ dùng chung. Giữ nguyên các assertion Red.

Lần chạy lại đạt 128/128 unit test và 3/3 XCUITest. testClozeNeedsExampleBeforeSavingGroup xác nhận nhắc nhập câu ví dụ và giữ màn hình chỉnh sửa. testCreateOnlyListeningAndSpeaking xác nhận chỉ có hai hàng Nghe và Nói. testCreateDeckFromLearn của AC1 vẫn đạt. VocabularyDraftTests kiểm tra thứ tự, mặc định, lựa chọn rỗng, ví dụ chung và bỏ cardTypes khi sửa. Release build thành công, kiểm tra không chứa auth giả đạt.

Giới hạn kiểm chứng là Playwright dùng stub, iOS Debug dùng dữ liệu trong bộ nhớ. Chưa kiểm tra giao diện với API thật, VoiceOver hoặc Dynamic Type trên thiết bị. Các test giao diện không đo tiến độ FSRS.

### PR #25 · CI và Red regression web · 30/12/2026

Trên ad444d3, GitHub Actions báo 5 lỗi workflow và 66 thay đổi enum ở các phản hồi cũ. Đã tách VocabularyProblemDetail cho API Deck/Card, giữ nguyên ProblemDetail của các API có trước. Chạy lại gen:api, :api-contract:classes, 13/13 fixture oasdiff 1.46.0 và so với origin/main không còn breaking change. Không dùng nhãn miễn kiểm tra.

Khai báo bốn lệnh Gradle còn thiếu cho srs và vocabulary. Fixture kiểm tra module mới dùng tên giả riêng vì vocabulary đã được include. Giữ kiểm tra cả quyền thiếu lẫn quyền thừa. Chạy python3 -B -m unittest discover -s .claude/hooks đạt 29/29 và tests/ci đạt 82/82.

GitGuardian báo hai lần dùng mật khẩu mẫu trong XCUITest. Ba ca UI trên CI dừng ở bước nhận diện phiên hoặc mở Học. Fixture LearnFixture dùng mật khẩu ngẫu nhiên theo lần chạy, chỉ truyền tới FakeAuthRepository trong Debug. Tìm nút Học độc lập với cấu trúc tab bar. Không bỏ assertion nghiệp vụ. Cần xác nhận lại GitGuardian trên GitHub vì bản quét trước thuộc commit cũ.

Trước khi thêm regression, 6/6 ca trang Học đạt. Chạy riêng từng ca mới bằng lệnh sau, mỗi lần đúng một thất bại. TypeScript và ESLint đạt.

```sh
for name in 'Regression xuống' 'Regression sửa' 'Regression xóa' 'Regression xác'; do
  mise exec -- pnpm --dir apps/web exec vitest run 'src/app/(shell)/learn/page.test.tsx' -t "$name"
done
```

| Ca | Kỳ vọng | Red |
|---|---|---|
| Xuống dòng | Chỉ đổi mặt sau, PUT giữ nguyên mặt trước | Water,\\nplease. thành Water,please. |
| Sửa | Tên truy cập chỉ rõ loại thẻ và mặt trước | Sửa water thiếu Nghe |
| Xóa | Tên truy cập chỉ rõ loại thẻ và mặt trước | Xóa water thiếu Nghe |
| Xác nhận xóa | Nêu Nghe và water khi chọn thẻ Nghe trong cặp Nghe và Nói | Có water nhưng thiếu Nghe |

Dừng trước Green regression. Chưa sửa giao diện web.

Kiểm chứng cục bộ sau sửa CI

- `mise exec -- ./gradlew build --continue` thành công. :app:test đạt 142/142, gồm 14 ca DeckCrudContractTest, 8 ca CardGenerationTest và các kiểm tra kiến trúc. `python3 -B -m unittest discover -s tests/evaluation` đạt 28/28.
- `.github/scripts/ios-ci.sh` đạt 128 unit test, 3 XCUITest và Release không có auth giả trên simulator đã lưu phiên. Trên máy sạch, đã tái hiện hộp thoại Save Password? che nút Học sau khi đăng nhập. Bổ sung xử lý Not Now cho đúng hộp thoại và đợi điều khiển sẵn sàng. Sau cài mới trên iPhone 18 Pro iOS 27.2, chạy `xcodebuild test` với các tùy chọn simulator ở trên và `-only-testing:EnglishUnlockedUITests` đạt 3/3. Nhật ký xác nhận đã chạm Not Now.
- Các kết quả trên là cục bộ. Chưa push bản sửa hoặc chạy lại GitHub Actions và GitGuardian trên commit mới.

### PR #25 · Green regression web · 30/12/2026

Trước khi sửa, chạy lại với `-t Regression` tái hiện 4/4 lỗi trên. Sau khi duyệt, chạy riêng từng bộ lọc với các lệnh Red, cả bốn đều đạt. Giữ nguyên các assertion đã duyệt.

- Mặt trước dùng textarea và hiển thị nhiều dòng. Khi chỉ sửa mặt sau, PUT dùng lại chuỗi gốc, kể cả CRLF mà trình duyệt chuẩn hóa thành LF trong textarea.
- Đếm các mặt trước trong một lượt duyệt danh sách. Với nội dung trùng, tên truy cập của nút sửa và xóa có thêm loại thẻ. Thẻ có mặt trước duy nhất vẫn dùng nhãn ngắn. Xác nhận xóa luôn nêu loại và mặt trước.
- [Playwright](../../apps/web/e2e/vocabulary.spec.ts) kiểm tra trên stub BFF. Mở bộ chứa hai thẻ Nghe và Nói có cùng mặt trước hai dòng, đổi mặt sau thẻ Nghe, kiểm tra ID và CRLF trong PUT. Chọn xóa thẻ Nói, kiểm tra nội dung xác nhận rồi hủy. Danh sách vẫn có hai thẻ.

```sh
mise exec -- pnpm --dir apps/web gen:api
mise exec -- pnpm --dir apps/web exec tsc --noEmit
mise exec -- pnpm --dir apps/web lint
mise exec -- pnpm --dir apps/web test
mise exec -- pnpm --dir apps/web test:e2e --workers=1
mise exec -- ./gradlew :app:test --tests 'com.englishunlocked.ArchitectureTest' --tests 'com.englishunlocked.architecture.*' --rerun
python3 apps/ios/scripts/strings.py --check
git diff --check
```

Kết quả cục bộ đạt 265/265 Vitest, 20/20 Playwright production, 4/4 ca từ vựng với cấu hình tạm chạy pnpm run dev, 35/35 kiểm tra kiến trúc (0 bỏ qua). TypeScript, ESLint, kiểm tra bản dịch và diff đều đạt.
