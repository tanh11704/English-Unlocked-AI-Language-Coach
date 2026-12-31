# AI Gateway · EUALC-20

Module nghiệp vụ gọi `AiGateway.execute(AiRequest)`. Router đọc `ai.ai_model_config` theo tên `AiTask` mỗi lần gọi. Task thiếu hoặc bị tắt trả về `null` trước khi gọi provider. Không có endpoint HTTP mới. SRS không cần gateway.

## Cấu hình

- Adapter hỗ trợ OpenAI Chat Completions dạng văn bản, không stream. Enum liệt kê cả tác vụ tương lai. Chỉ bật task tương thích với adapter.
- Cấp `AI_OPENAI_API_KEY` qua secret của môi trường chạy. `ai.provider.enabled` mặc định `true`; khi đặt `false`, `GatewayConfiguration` không đăng ký `OpenAiAdapter` và `AiGateway.execute` trả `null` trước khi gọi provider hay ghi `ai.ai_usage_log` (dùng cho kiểm thử và vận hành khi tắt AI provider). `ai.openai.timeout` mặc định 10 giây mỗi lần thử. `ai.openai.breaker-threshold` mặc định 5 lượt gọi liên tiếp thất bại do I/O sau retry. HTTP 429, 5xx và lỗi I/O được thử lại tối đa hai lần sau 100 và 200 ms.
- Đặt `provider=openai`, `model` theo cấu hình triển khai. Trong `params`, khai báo hai đơn giá không âm `input_usd_per_million` và `output_usd_per_million` bằng USD trên một triệu token. Thiếu giá sẽ dừng trước khi gọi. Chi phí được làm tròn đến sáu chữ số thập phân.
- `promptRef` có dạng `agent/version`. Gradle đóng gói `prompt.md` và `schema.json` từ thư mục tương ứng trong `prompts/`. Chỉ dùng phiên bản đã đánh giá. Truyền dữ liệu người học qua `vars`, được mã hóa JSON và bọc trong `<user_content>`. Gateway kiểm tra JSON Schema trước khi trả nội dung.
- Mỗi lượt gọi logic ghi một dòng `ai.ai_usage_log` và một span `ai.execute`. Trạng thái gồm `success`, `invalid_output` và `provider_error`. Khi không nhận được usage, token và chi phí ghi 0, không dùng để đối soát hóa đơn. Không đưa nội dung người học vào span. Bên gọi xử lý ngoại lệ riêng với lỗi làm bài.

## Kiểm tra

Chạy `mise exec -- ./gradlew :modules:ai-gateway:check :app:test` từ root với Docker. Test dùng PostgreSQL pgvector qua Testcontainers, HTTP loopback và OTel trong bộ nhớ. Không cần API key thật.

## Prompt Registry · EUALC-21

Mỗi agent khai báo trạng thái trong `prompts/<agent>/registry.properties`, ví dụ:

```properties
v1=RETIRED
v2=ACTIVE
v3=CANARY
v4=DRAFT
```

Với `promptRef` chỉ định phiên bản, gateway chỉ chấp nhận ACTIVE và CANARY. Bên gọi chọn phiên bản canary. Gateway không tự chia traffic hay tự chuyển sang bản khác. Thiếu đăng ký, trạng thái lạ, DRAFT, RETIRED hoặc thiếu tài nguyên đều dừng trước khi gọi provider.

Gradle đóng gói registry cùng `<version>/prompt.md` và `<version>/schema.json`. Khi đổi trạng thái cần build và triển khai lại. Giữ cấu trúc thư mục EUALC-20 theo quyết định cho EUALC-21 dù Jira và AI Prompt Spec ghi `<version>.md`.

## PromptRenderer · EUALC-21

Trong `prompt.md`, viết bảy phần theo thứ tự base, phương pháp dạy, personality, profile, memory, topic, correction. Mỗi phần một dòng hoặc tách các phần nhiều dòng bằng dòng `---`. Renderer nối schema của phiên bản làm lớp thứ tám. Chỉ phiên bản cũ được đánh dấu rõ bằng `legacy/v1=true` trong registry của agent (thay `v1` theo phiên bản) mới dùng một khối chỉ dẫn. Các phiên bản khác phải có đúng bảy phần không trống.

Biến `{{topic}}` trở thành tham chiếu `user_content["topic"]` trong system message. Giá trị nằm trong JSON ở user message, với dấu ngoặc nhọn HTML được escape. Thiếu khóa thì dừng trước khi gọi model. Không diễn giải lại placeholder nằm trong giá trị.

Với CHAT_FAST, renderer dùng giới hạn bảo thủ 3.000 byte UTF-8 cho user message đã escape, gồm cả thẻ và JSON. Đây là cận trên cho số token với byte-level BPE, có thể cắt sớm với văn bản đa byte. Giữ các biến ngoài context, rồi phân bổ cho profile (tối đa 200 byte), topic và memory theo thứ tự đó. Nếu riêng phần cố định đã vượt giới hạn, request bị từ chối.

## OutputValidator và repair · EUALC-21

Mỗi kết quả phải chứa đúng một giá trị JSON khớp schema gốc. Nếu sai, gateway tìm route `OUTPUT_REPAIR` qua cùng ModelRouter. Cấu hình một model chi phí thấp trong `ai.ai_model_config` với hai đơn giá như trên. Khi route thiếu hoặc bị tắt, gateway trả lỗi. Không tự động chọn model khác.

Chỉ có một lượt repair logic. Retry lỗi mạng của adapter vẫn áp dụng riêng. Kiểm tra lại bằng chính schema ban đầu và dừng nếu kết quả vẫn sai. Mỗi lượt có một dòng usage và span riêng. Khi sửa thành công, lượt đầu ghi `invalid_output`, lượt sau ghi `success`. Model không ghi dữ liệu nghiệp vụ.

System message của lượt repair là JSON chứa task `OUTPUT_REPAIR`, mã lỗi `SCHEMA_MISMATCH` và `output_schema` của phiên bản gốc. User message chỉ chứa `invalid_output` đã escape trong `<user_content>`. Không gửi lại biến hay chỉ dẫn của lượt đầu. Output lỗi có thể chứa dữ liệu học viên nên chỉ cấu hình route repair với provider được phép xử lý dữ liệu đó.

## Đánh giá phiên bản · EUALC-22

Từ root, chạy `mise exec -- ./gradlew aiEval --suite=smoke`.
[Hướng dẫn evaluation](../../../evaluation/README.md) mô tả fixture, cấu hình live
và điều kiện promote. Runner nằm trên test classpath, dùng gateway và chấm
phản hồi đầu tiên theo schema trước repair. Nó không đi kèm jar production.

## Budget Guard · EUALC-35

[Thiết kế và quyết định ngưỡng](../../../docs/specs/EUALC-35.md). Sau migration, bảng `ai.budget` trống nên gateway giữ nguyên hành vi cũ. Để bật kiểm soát chi phí cho một kỳ, cấu hình các bước sau.

1. Tạo cấu hình đích đang bật trong `ai.ai_model_config`. Chọn model tương thích với prompt và schema gốc, có đơn giá thấp hơn. Gateway so sánh giá trên một triệu token trong `params`. Cả hai đơn giá phải không tăng và ít nhất một giá phải giảm. Nếu giá bằng nhau hoặc một giá tăng, gateway dừng trước khi gọi và không ghi audit chuyển model. Tên provider được so sánh không phân biệt chữ hoa thường.
2. Đặt `degrade_to` của task gốc bằng **tên task đích**. Cấu hình cả `OUTPUT_REPAIR` nếu cần sửa output khi vượt ngân sách.
3. Đặt `limit_usd` cho `DAILY` hoặc `MONTHLY` theo lịch UTC dựa trên thời gian PostgreSQL. Dùng `GLOBAL` với `scope_ref` null hoặc `USER` với UUID chuẩn của người dùng. Lượt gọi thiếu userId chỉ xét GLOBAL.

Trước mỗi lượt, nếu có hạn mức bị vượt (> 100%), router chọn đích một lần và ghi quyết định vào `ai.budget_audit`. Nếu đích thiếu, bị tắt hoặc trùng provider và model gốc, gateway dừng trước khi gọi provider. Lượt chính trả null, lượt sửa báo output không hợp lệ. Chi phí vẫn ghi theo task gốc với model thực dùng. Các lượt đang xử lý chưa có chi phí trong log nên ngân sách không phải trần chi tiêu tuyệt đối.

Chạy `mise exec -- ./gradlew :modules:ai-gateway:check :modules:ai-gateway:jacocoTestReport :app:test` với Docker để kiểm tra migration, routing, coverage domain và ArchUnit.

## Cấu hình Personality · EUALC-28

Với `CHAT_FAST` và `personality/*`, `ProfileAwareGateway` trong `:app` thay
`personalityId` và `roastLevel` của caller bằng giá trị đã lưu trong hồ sơ khi request có
`userId` ([EUALC-29](../../../docs/specs/EUALC-29.md)). Giá trị của caller chỉ được dùng khi
thiếu `userId` hoặc người học chưa có hồ sơ. Tài khoản không hoạt động nhận lỗi 401
trước khi gọi model.

Với `CHAT_FAST` và `personality/v1`, caller cung cấp `personalityId`, `roastLevel`,
`turnsSinceLastJoke` (khoảng cách từ lượt đùa gần nhất, dùng 3 nếu chưa đùa)
và `clearErrorCount` từ trạng thái phiên. Không lấy các bộ đếm từ văn bản người học.
Renderer kiểm tra mã và miền giá trị trước khi chèn cấu hình JSON vào lớp personality.
`maxJokes` do gateway tính lại, kể cả khi caller truyền sẵn giá trị.

Mức 0 không đùa. Mức 1 và 2 cho phép tối đa một câu đùa cách nhau ít nhất
3 và 2 lượt tương ứng. Mức 3 tối đa một câu cho mỗi lỗi rõ ràng.
HR_RECRUITER và IELTS_EXAMINER luôn có giới hạn 0.
Đây là giới hạn gửi tới model. [Personality v1](../../../prompts/personality/v1/prompt.md)
cần thêm `profile` và `learnerText`. Phản hồi có `reply`, `roastLevel` và `jokes`.
[Safety eval](../../../evaluation/README.md) dùng dữ liệu giả lập, chưa có
đánh giá model thực tế. Registry của ứng dụng vẫn chặn v1 ở trạng thái DRAFT.

### Phiên hỗ trợ · PER-03/04

Mỗi hội thoại dùng một `api.CoachingSession` riêng. Tạo snapshot ban đầu khi
bắt đầu phiên. Mỗi lượt gọi `session.nextTurn(signals)` một lần rồi dùng
`signals + snapshot.variables()` trong `AiRequest.vars`. Giữ snapshot cho lượt
sau. Khi retry hoặc sửa JSON, dùng lại snapshot của lượt đã bắt đầu. Không dùng
chung trạng thái giữa tài khoản hoặc giữa các phiên.

- `seriousMode=true` giữ mức 0 đến hết phiên. `interview=true` khóa mức 0 trong phỏng vấn.
- Caller truyền cờ `modelFrustrated`, `repeatedHints`, bộ đếm `consecutiveSameErrors`
  và câu hiện tại `learnerText`. Các cờ và số đếm phải lấy từ trạng thái tin cậy.
  Chỉ văn bản được dùng cho nhận dạng cụm từ. Snapshot không chứa văn bản.
- Khi có tín hiệu mới, `turnsSinceFrustration` về 0. Các giá trị 0–4 buộc
  `roastLevel` và `maxJokes` về 0. Từ 5, dùng mức trong hồ sơ nếu không khóa.
- Với `personality/v1`, sau JSON Schema, kiểm tra từng chuỗi trong phản hồi,
  kể cả sau OUTPUT_REPAIR. Lời xúc phạm bị phát hiện dừng ở gateway với
  `invalid_output`. Không ghi nội dung vào lỗi và không gửi phản hồi đó để sửa tiếp.
  Lọc từ và cụm từ Việt–Anh có thể bỏ sót châm biếm hoặc chặn nhầm trích dẫn.

Màn Luyện AI hiện giữ cờ trong bộ nhớ cục bộ. Chưa có endpoint hội thoại
để chuyển cờ tới caller hoặc đồng bộ giữa các thiết bị. Xem
[bằng chứng kiểm thử](../../../docs/specs/EUALC-28.md).
