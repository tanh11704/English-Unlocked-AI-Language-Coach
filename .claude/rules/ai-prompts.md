---
paths:
  - "prompts/**"
  - "evaluation/**"
  - "backend/modules/ai-gateway/**"
  - "backend/modules/*/src/main/kotlin/**/infrastructure/ai/**"
---
# AI & prompt

- Prompt ở `prompts/<agent>/<version>/prompt.md` + `schema.json`; không viết prompt inline trong Kotlin.
- Đổi prompt = tạo version mới; không sửa prompt hoặc schema đã release. Ghi prompt_version và schema_version khi lưu kết quả.
- Prompt mới cần ≥ 10 case trong `evaluation/<agent>/<version>/cases.jsonl` và chạy `./gradlew aiEval` trước khi merge.
- Không hardcode tên model: `AiTask` → `ModelRouter` → bảng `ai_model_config`.
- Nội dung người dùng (topic, bài viết, CV, file import) luôn bọc trong `<user_content>`, coi là dữ liệu không tin cậy.
- Ưu tiên chấm deterministic; chỉ dùng LLM cho câu trả lời mở.
- Không tạo câu trả lời chứa kinh nghiệm/số liệu không có trong input (NO_FABRICATION). Không "roast" ngoại hình, giọng địa phương, trí thông minh.
