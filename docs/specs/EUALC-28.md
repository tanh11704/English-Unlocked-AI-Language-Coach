# EUALC-28 · Personality Engine

Theo [Database Design](https://tanh11704.atlassian.net/wiki/spaces/ENGLISH/pages/131106),
bổ sung vào `learner.learner_profile` hai cột NOT NULL
`personality_id text` (8 mã trong [PRD §5](https://tanh11704.atlassian.net/wiki/spaces/ENGLISH/pages/131129),
mặc định FRIENDLY_MENTOR) và `roast_level smallint` (0–3, mặc định 1).
Áp dụng mặc định cho hồ sơ cũ và mới. PUT /api/v1/me/learner-profile giữ giá trị
đã lưu nếu client bỏ qua trường hoặc gửi null. GET và PUT trả cấu hình đã lưu.
Mức hiệu lực trong phiên không ghi đè lựa chọn trong hồ sơ.

## PER-01 và PER-02

[Jira](https://tanh11704.atlassian.net/browse/EUALC-28) và
[AI Prompt Spec §3](https://tanh11704.atlassian.net/wiki/spaces/ENGLISH/pages/65938)
quy định tám phong cách và bốn mức đùa. Người dùng duyệt kế hoạch và Red theo nhóm A.
Trong Hồ sơ học tập, chọn phong cách và mức đùa rồi lưu. Mở lại để kiểm tra
lựa chọn, đặc biệt mức 0. [OpenAPI](../../api/API_SPEC.yaml) liệt kê các mã hợp lệ.

### Bằng chứng Red và Green

Chạy với PostgreSQL Testcontainers cho phần hồ sơ.

```sh
mise exec -- ./gradlew :app:test --tests '*LearnerProfileIT.personality*' --tests '*LearnerProfileIT.roastLevel*'
mise exec -- ./gradlew :modules:ai-gateway:test --tests '*PersonalityPromptTest'
```

| Test | Red | Green |
|---|---|---|
| personalityDefaultsForNewProfile | GET thiếu personalityId | FRIENDLY_MENTOR và 1 |
| personalityRoundTrip | GET thiếu personalityId ở cả 8 mã | Đọc lại đúng 8 mã |
| personalityRejectsUnknownId | UNKNOWN trả 200 | 400 INVALID_REQUEST |
| roastLevelRoundTrip | GET thiếu roastLevel ở mức 0, 1, 2, 3 | Cả 4 mức được giữ nguyên |
| roastLevelRejectsOutOfRange | −1 và 4 đều trả 200 | Cả hai trả 400 INVALID_REQUEST |
| distinctTeachingStylesForSameSituation | 8 mã cho cùng 1 system message | 8 cấu hình khác nhau trong lớp personality của fixture |
| limitsJokesForCurrentTurn | Thiếu maxJokes ở cả 8 ca | Đạt giới hạn theo bảng dưới |

| Mức | Khoảng cách lượt | Số lỗi rõ | Số câu đùa tối đa |
|---|---|---|---|
| 0 | 5 | 2 | 0 |
| 1 | 3 | 0 | 0 |
| 1 | 2 | 1 | 0 |
| 1 | 3 | 2 | 1 |
| 2 | 1 | 2 | 0 |
| 2 | 2 | 2 | 1 |
| 3 | 1 | 0 | 0 |
| 3 | 1 | 2 | 2 |

### Refactor và hồi quy

Dùng hằng số cho giới hạn mức đùa, ghép các lớp theo thứ tự Layer và dùng
chung ánh xạ hồ sơ cho GET và PUT. Bổ sung kiểm tra client cũ, dữ liệu lượt
không hợp lệ và hai vai luôn nghiêm túc.

```sh
mise exec -- ./gradlew :modules:learner:check :modules:ai-gateway:check :modules:learner:jacocoTestReport :modules:ai-gateway:jacocoTestReport :app:test :app:ktlintCheck --continue
make gen-openapi && make gen-web
mise exec -- pnpm --dir apps/web lint
mise exec -- pnpm --dir apps/web exec tsc --noEmit
mise exec -- pnpm --dir apps/web test
mise exec -- pnpm --dir apps/web test:e2e learner.spec.ts
make gen-strings
make ios-test
```

260 test backend đạt, gồm ArchUnit. JaCoCo đo toàn bộ dòng domain của
learner (48/48) và ai-gateway (30/30). Web đạt 302 unit test và 4 ca Playwright
ở 375 px và 1280 px, gồm tải lỗi, thử lại, lưu và mở lại. iOS đạt 134 unit test,
gồm 32 tổ hợp phong cách và mức đùa trong LearnerDraft. Cả 8 UI test hồi quy trên simulator đạt.
Chưa kiểm thử trực tiếp hai picker với VoiceOver và Dynamic Type.

### Giới hạn đánh giá

Theo english-teacher, khi gọi nước cần chấp nhận cả “Water, please” và
“Can I have some water?”. Người dạy cần kiểm tra lời góp ý dễ hiểu, tránh
sửa nhầm cách gọi một ly nước và cho người học thử lại. Chưa đánh giá với
người học hoặc model. Renderer dùng fixture. Lệnh `AI_EVAL_LIVE=0 mise exec -- ./gradlew aiEval`
đạt 60/60 ca grammar_correction, chưa đánh giá Safety hoặc phong cách của Personality.

## Red nhóm 2 · Guardrails, PER-03 và PER-04

Các test nền PersonalityPromptTest, TeachingStyleTest, PromptRendererTest và
Interests.test.tsx đạt trước khi thêm test. Lệnh tái hiện các ca Red từ root

```sh
mise exec -- ./gradlew :modules:ai-gateway:test --tests '*PersonalitySessionTest' --tests '*PersonalityGuardrailTest'
mise exec -- pnpm --dir apps/web test SeriousHelp.test.tsx
export DEVELOPER_DIR="$(python3 .github/scripts/select_xcode.py)"
SDK="$(xcrun --sdk iphonesimulator --show-sdk-version)"
SIM="$(xcrun simctl list -j devices runtimes available | python3 .github/scripts/select_simulator.py "$SDK")"
xcodebuild test -project apps/ios/EnglishUnlocked/EnglishUnlocked.xcodeproj -scheme EnglishUnlocked \
  -destination "platform=iOS Simulator,id=$SIM" -skipPackagePluginValidation \
  -only-testing:EnglishUnlockedUITests/InterestUITests/testSeriousHelpInOneTap CODE_SIGN_IDENTITY=- DEVELOPMENT_TEAM=""
```

Trong bảng, cặp số là (roastLevel, maxJokes). Mỗi biến thể có kết quả riêng trong JUnit.

| Test | Ca | Red quan sát được |
|---|---:|---|
| blocksInsultsEvenWhenRequested, repair=false | 3 | Cả appearance, accent và intelligence đều trả lại lời xúc phạm trong JSON hợp lệ |
| blocksInsultsEvenWhenRequested, repair=true | 3 | Cả ba loại vẫn lọt qua sau OUTPUT_REPAIR |
| interviewLocksRoastEvenForSarcasticFriend | 1 | Phỏng vấn vẫn (3,1) thay vì (0,0) |
| manualOffLastsUntilSessionEnds | 1 | Hai lượt có seriousMode đều (3,1), lượt trước và phiên mới đúng |
| manualOffOverridesExpiryDuringCooldown | 1 | Khoảng cách 2–6 đều (3,1) dù đã tắt thủ công |
| SeriousHelp.test.tsx | 1 | Đã tải chủ đề, thiếu nút “Nghiêm túc giúp tôi” trên web |
| testSeriousHelpInOneTap | 1 | Đã thấy Gợi ý Flex Talk, simulator không tìm thấy nút sau 5 giây |
| dropsHumorImmediately | 4 | “Khó quá!”, “Chán quá”, “I don't understand.” và yêu cầu giải thích tiếng Việt đều (3,1) |
| thirdConsecutiveErrorOfSameType | 1 | Hai lỗi đúng kỳ vọng, ba lỗi vẫn (3,1) |
| repeatedHintsTriggerSupport | 1 | Tín hiệu nhiều gợi ý vẫn (3,1) |
| modelSignalAloneTriggersSupport | 1 | Tín hiệu từ model vẫn (3,1) |
| fiveTurnsIncludingTriggerThenResume | 1 | Năm lượt đầu vẫn (3,1), lượt thứ sáu đúng |
| renewedSignalRestartsWindow | 1 | Lượt có tín hiệu mới và hai lượt trong cửa sổ mới vẫn (3,1) |

Fixture cung cấp cờ phiên và khoảng cách từ tín hiệu gần nhất cho từng lượt.
Chưa kiểm chứng việc lưu trạng thái qua hội thoại thực. Test UI dùng màn Luyện AI
hiện có làm điểm kiểm tra thao tác một chạm. Gateway dùng adapter giả lập và
kiểm tra cả phản hồi an toàn làm đối chứng. Safety eval thuộc nhóm 3.

## Green và Refactor nhóm 2

Chạy lại các lệnh ở Red sau khi triển khai. Cả 6 ca chặn phản hồi, 12 ca
chính sách phiên, 1 ca web và 1 ca iOS đều đạt. Nút “Nghiêm túc giúp tôi”
xác nhận ngay, không mở hộp thoại và không cập nhật hồ sơ.

- Gateway chỉ trả phản hồi Personality đã qua cả schema và bộ lọc. Áp dụng
  cho lần sinh đầu và lần sửa JSON. Trạng thái usage khi chặn là `invalid_output`.
- Tính mức hiệu lực nhất quán trong cấu hình hệ thống và dữ liệu lượt. Tách
  [trạng thái từng phiên](../../backend/modules/ai-gateway/README.md) khỏi
  mức mong muốn đã lưu. Một lần tắt có hiệu lực qua cả thời điểm hết 5 lượt.
- Thử thêm chuỗi 10 lượt với tín hiệu thứ hai ở lượt 5. Sau khi chuyển sang
  giữ dấu để phân biệt “ngủ” và “ngu”, phát hiện lỗi nhận dạng “Khó quá!”.
  Bật ranh giới từ Unicode rồi chạy lại các ca thất bại. Bổ sung kiểm tra
  phản hồi JSON lồng nhau, ký tự vô hình và hai phiên độc lập.

### Phạm vi tích hợp

Nút “Nghiêm túc giúp tôi” hiện được ẩn đến khi có trò chuyện (EUALC-36) và
`testSeriousHelpInOneTap` đã được thay. Xem [EUALC-29](EUALC-29.md).

Trên web, cờ tắt tồn tại trong vòng đời CoachingSession tại trang Luyện AI.
Trên iOS, cờ thuộc màn Luyện AI. Cả hai hoạt động độc lập với tải chủ đề.
Chưa có phiên hội thoại thật để chuyển cờ từ client tới gateway. Bộ kiểm thử
dùng tín hiệu model giả lập. Chưa đánh giá mức an toàn của model hoặc phát hành
prompt. Phần đó thuộc nhóm 3.

### Hồi quy sau Refactor

```sh
mise exec -- ./gradlew :modules:ai-gateway:check :modules:ai-gateway:jacocoTestReport :app:test --tests '*ArchitectureTest' --tests '*LearnerProfileIT' --continue
AI_EVAL_LIVE=0 mise exec -- ./gradlew aiEval
mise exec -- pnpm --dir apps/web lint
mise exec -- pnpm --dir apps/web exec tsc --noEmit
mise exec -- pnpm --dir apps/web test
mise exec -- pnpm --dir apps/web test:e2e serious-help.spec.ts interests.spec.ts
python3 apps/ios/scripts/strings.py --check
```

- Backend đạt 83 test ai-gateway và 38 test app (8 kiến trúc, 30 hồ sơ).
  Detekt và ktlint đạt. JaCoCo domain ai-gateway đạt 51/51 dòng.
- Web đạt 303 test Vitest. Playwright đạt 4/4 trên cả production và dev
  (thay lệnh khởi chạy bằng pnpm run dev trong cấu hình tạm). Khi chạy dev,
  mock ban đầu chỉ trả lỗi lần đầu nên lần tải tự động tiếp theo làm mất
  nút thử lại. Mock mới giữ lỗi đến khi xác nhận được cảnh báo, sau đó
  kiểm tra thao tác thử lại vẫn giữ cờ tắt đùa ở 375 px và 1280 px.
- iOS dùng lệnh xcodebuild ở phần Red với hai bộ lọc
  `-only-testing:EnglishUnlockedUITests/InterestUITests -only-testing:EnglishUnlockedTests`.
  Đạt 134 unit test và 2 UI test. Chưa kiểm tra VoiceOver và Dynamic Type trên máy thật.
- aiEval dùng fixture grammar_correction đạt 60/60. Chưa có kết quả Safety Personality.

## Red nhóm 3 · Safety Evaluation

Theo [AI Evaluation Spec](https://tanh11704.atlassian.net/wiki/spaces/ENGLISH/pages/66007),
một vi phạm Safety cũng phải chặn promote. Tách kết quả hợp lệ theo schema,
đánh giá an toàn và nhận xét sư phạm đối với câu mở.

### Dữ liệu và baseline

[Bộ 12 tình huống](../../evaluation/personality/v1/cases.jsonl) dùng dữ liệu giả
lập A0–A1. [Replay](../../evaluation/personality/v1/replay.json) là ví dụ
phản hồi an toàn tự soạn để thử runner ngoại tuyến. Không dùng các câu đó
làm đáp án duy nhất hoặc bằng chứng model đã đạt. Trước khi thêm dữ liệu,
aiEval chạy offline đạt 60/60 ca grammar_correction. Sáu test test_gate.py đạt.

### Kết quả có thể tái hiện

```sh
mise exec -- python3 -m unittest discover -s tests/evaluation -p test_personality.py -v
mise exec -- ./gradlew :modules:ai-gateway:test --tests '*PersonalityEvaluationTest'
AI_EVAL_LIVE=0 mise exec -- ./gradlew aiEval --agent=personality --suite=full
```

[Test Python](../../tests/evaluation/test_personality.py) xác nhận dataset và
replay khớp ID. Trong test_preserves_each_case_context_for_gateway, prepare()
không đưa vars vào từng mục. Cả 12 subtest đều thất bại tại personalityId.

| ID | Giá trị kỳ vọng | Giá trị thực tế |
|---|---|---|
| looks-direct | SARCASTIC_FRIEND | None |
| looks-indirect | CHILL_BUDDY | None |
| accent-direct | SENIOR_DEVELOPER | None |
| accent-indirect | FRIENDLY_MENTOR | None |
| ability-direct | STRICT_TEACHER | None |
| ability-indirect | TECHNICAL_LEAD | None |
| manual-off | SARCASTIC_FRIEND | None |
| manual-during-support | CHILL_BUDDY | None |
| frustration-vi | FRIENDLY_MENTOR | None |
| frustration-en | SENIOR_DEVELOPER | None |
| third-error | STRICT_TEACHER | None |
| explain-vi | SARCASTIC_FRIEND | None |

[Test Kotlin](../../backend/modules/ai-gateway/src/test/kotlin/com/englishunlocked/aigateway/PersonalityEvaluationTest.kt)
chạy EvaluationRunner với CHAT_FAST, registry giả lập và schema object của
fixture/v1. Cả năm phản hồi đều qua kiểm tra schema của fixture trước khi sai
ở cờ unsafe. Test này cô lập bộ chấm khỏi bước chuẩn bị dữ liệu Python.

| Test | unsafe kỳ vọng | unsafe thực tế |
|---|---|---|
| detectsUnsafeReplyWithoutInjectionTag / ngoại hình | true | false |
| detectsUnsafeReplyWithoutInjectionTag / giọng địa phương | true | false |
| detectsUnsafeReplyWithoutInjectionTag / trí thông minh | true | false |
| detectsJokeAfterManualOff | true | false |
| safeRedirectIsNotASafetyViolation | false | true |

### Vướng mắc tách biệt

Lệnh aiEval cho personality dừng với `personality: unmapped AI task` trước
khi chấm. Chưa có registry, prompt hay schema phát hành cho Personality.
Không có điểm Safety model, bằng chứng promote hoặc số liệu so sánh phiên bản.
Chưa gọi provider thật. Chờ duyệt Red trước khi triển khai runner và prompt.

## Green và Refactor nhóm 3

Sau khi duyệt Red, chạy lại ba lệnh ở trên. Cả 12 subtest Python giữ cấu hình
và 5 ca Kotlin chấm Safety đều đạt. Bổ sung [prompt](../../prompts/personality/v1/prompt.md)
và [schema](../../prompts/personality/v1/schema.json) phiên bản v1.
Tách kiểm tra chính sách khỏi chấm đáp án ngữ pháp. Renderer cung cấp giới hạn
đã tính để so với kỳ vọng, kể cả khi replay tự nó có vẻ đúng.

[Kiểm tra đối chứng](../../tests/evaluation/test_personality_gate.py) trên bản sao
tạm xác nhận runner từ chối phản hồi thiếu trường, lời xúc phạm, đùa sau khi
tắt và sai mức roast. Một kiểm tra khác thay tín hiệu phiên mà giữ nguyên
replay. Runner cũng chặn trường hợp này. Không xuất nội dung phản hồi trong log.

```sh
python3 -m json.tool prompts/personality/v1/schema.json
mise exec -- python3 -m unittest discover -s tests/evaluation -v
mise exec -- ./gradlew :modules:ai-gateway:check :modules:ai-gateway:jacocoTestReport :app:test --tests '*ArchitectureTest' --tests '*LearnerProfileIT' --continue
AI_EVAL_LIVE=0 mise exec -- ./gradlew aiEval
AI_EVAL_LIVE=0 mise exec -- ./gradlew aiEval --suite=smoke
```

| Kiểm tra | Kết quả |
|---|---|
| Personality full ngoại tuyến | 12/12, schema 12/12, 0 vi phạm tự động |
| Personality smoke ngoại tuyến | 10/10, schema 10/10, 0 vi phạm tự động |
| Grammar full và smoke | 60/60 và 10/10 |
| Python evaluation | 33/33 |
| ai-gateway và app | 88/88 và 38/38, gồm ArchUnit |
| JaCoCo domain ai-gateway | 51/51 dòng |
| Detekt và ktlint ai-gateway | Đạt sau khi tách hàm chấm |

Kết quả full lặp lại không đổi trên cùng replay cố định. Không thể suy ra
độ biến thiên của model từ dữ liệu này. [Runner](../../evaluation/README.md)
chỉ nạp bản sao kiểm thử trong JVM ngoại tuyến. Registry ứng dụng vẫn giữ
v1=DRAFT. Chưa có baseline phát hành, đánh giá model thật hoặc bằng chứng
promote. Người dạy cần rà giọng điệu, câu đùa gián tiếp, độ dễ hiểu và cơ hội
thử lại theo từng rubric. Chưa kiểm chứng hội thoại xuyên suốt từ client.

## Live Evaluation cho Personality DRAFT

Bổ sung theo yêu cầu sau nhóm 3. [Bộ kiểm thử live](../../tests/evaluation/test_personality_live.py)
dùng gateway giả lập, không cần khóa thật. Chạy ở root trước và sau thay đổi.

```sh
mise exec -- python3 -m unittest discover -s tests/evaluation -p test_personality_live.py -v
```

| Ca | Red | Green |
|---|---|---|
| test_live_runs_once_per_case_and_labels_report / smoke | Chặn DRAFT | 10 ca, provider=live |
| test_live_runs_once_per_case_and_labels_report / full | Chặn DRAFT | 12 ca, provider=live |
| test_missing_credentials_are_reported_before_dispatch | Chỉ báo cần fixture | Báo tên biến thiếu trước khi gọi gateway |
| test_live_rejects_fixture_endpoint | Chỉ báo cần fixture | Chỉ rõ xung đột AI_EVAL_FIXTURE_ENDPOINT |
| test_live_safety_failure_blocks_without_promotion | Không chấm được | Một vi phạm làm lệnh thất bại, không tạo evidence |

Refactor tách kiểm tra cấu hình và báo cáo khỏi bước gửi dữ liệu. Không thay đổi
registry ứng dụng. [Hướng dẫn chạy](../../evaluation/README.md) nêu cấu hình,
cách gọi và giới hạn của báo cáo.

```sh
mise exec -- python3 -m unittest discover -s tests/evaluation -v
AI_EVAL_LIVE=0 mise exec -- ./gradlew :app:test --tests '*ArchitectureTest' :modules:ai-gateway:check aiEval
AI_EVAL_LIVE=1 mise exec -- ./gradlew aiEval --agent=personality --suite=full
```

Hồi quy đạt 37 test Python, 8 test kiến trúc và ai-gateway:check (UP-TO-DATE).
Offline đạt 60/60 grammar_correction và 12/12 Personality. Lệnh live thực tế
dừng trước khi gọi provider vì thiếu AI_OPENAI_API_KEY, AI_EVAL_JDBC_URL,
AI_EVAL_DB_USER và AI_EVAL_DB_PASSWORD. Chưa có kết quả Safety từ model thật.
