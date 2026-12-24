# ADR-005 · AI Gateway + Model Router

- Trạng thái: Đã chấp nhận, module `ai-gateway` chưa được hiện thực
- Cập nhật: 28/11/2026

## Bối cảnh
Các tác vụ AI khác nhau về chất lượng, tốc độ và chi phí. Nếu từng module gọi thẳng provider, việc đổi model và kiểm soát chi phí sẽ khó.

## Quyết định
Mọi lời gọi LLM, STT và TTS đi qua module `ai-gateway`. Module nghiệp vụ chọn `AiTask`, `ModelRouter` tra `ai_model_config` để chọn model. Không ghi cứng tên model trong logic nghiệp vụ.

## Hệ quả
- Đổi model hoặc provider bằng cấu hình.
- Token, độ trễ và chi phí được ghi ở một nơi.
- `ai-gateway` không phụ thuộc module nghiệp vụ. `srs` không phụ thuộc `ai-gateway`, nên ôn tập vẫn chạy khi AI lỗi.
- Output AI phải qua JSON Schema trước khi domain quyết định lưu. LLM không ghi database.
