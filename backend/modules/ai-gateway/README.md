# AI Gateway · EUALC-20

Module nghiệp vụ gọi `AiGateway.execute(AiRequest)`. Router đọc `ai.ai_model_config` theo tên `AiTask` mỗi lần gọi. Task thiếu hoặc bị tắt trả về `null` trước khi gọi provider. Không có endpoint HTTP mới. SRS không cần gateway.

## Cấu hình

- Adapter hỗ trợ OpenAI Chat Completions dạng văn bản, không stream. Enum liệt kê cả tác vụ tương lai. Chỉ bật task tương thích với adapter.
- Cấp `AI_OPENAI_API_KEY` qua secret của môi trường chạy. `ai.openai.timeout` mặc định 10 giây mỗi lần thử. `ai.openai.breaker-threshold` mặc định 5 lượt gọi liên tiếp thất bại do I/O sau retry. HTTP 429, 5xx và lỗi I/O được thử lại tối đa hai lần sau 100 và 200 ms.
- Đặt `provider=openai`, `model` theo cấu hình triển khai. Trong `params`, khai báo hai đơn giá không âm `input_usd_per_million` và `output_usd_per_million` bằng USD trên một triệu token. Thiếu giá sẽ dừng trước khi gọi. Chi phí được làm tròn đến sáu chữ số thập phân.
- `promptRef` có dạng `agent/version`. Gradle đóng gói `prompt.md` và `schema.json` từ thư mục tương ứng trong `prompts/`. Chỉ dùng phiên bản đã đánh giá. Truyền dữ liệu người học qua `vars`, được mã hóa JSON và bọc trong `<user_content>`. Gateway kiểm tra JSON Schema trước khi trả nội dung.
- Mỗi lượt gọi logic ghi một dòng `ai.ai_usage_log` và một span `ai.execute`. Trạng thái gồm `success`, `invalid_output` và `provider_error`. Khi không nhận được usage, token và chi phí ghi 0, không dùng để đối soát hóa đơn. Không đưa nội dung người học vào span. Bên gọi xử lý ngoại lệ riêng với lỗi làm bài.

## Kiểm tra

Chạy `mise exec -- ./gradlew :modules:ai-gateway:check :app:test` từ root với Docker. Test dùng PostgreSQL pgvector qua Testcontainers, HTTP loopback và OTel trong bộ nhớ. Không cần API key thật.
