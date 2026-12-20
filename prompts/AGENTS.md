# Prompt
Đọc AI Prompt Spec & Personality Engine, AI Evaluation Spec và Security & Privacy Spec trên ENGLISH, cùng ../.claude/rules/ai-prompts.md. Xem [mẫu](../.claude/skills/new-prompt/template.md). Tách instruction, dữ liệu không tin cậy và output có schema. Ưu tiên chấm deterministic. Dùng dữ liệu giả lập. Lưu case tại `evaluation/<agent>/<version>/cases.jsonl`. Giữ nguyên bộ case đã phát hành. So sánh hành vi theo ID ca chung, kiểm tra mỗi output với schema đúng phiên bản.

Từ root chạy `python3 -m json.tool prompts/<agent>/<version>/schema.json` để kiểm tra cú pháp. Prompt không build riêng. Tìm task bằng `mise exec -- ./gradlew tasks --all`. Chạy `mise exec -- ./gradlew aiEval` khi đã đăng ký. Chưa có runner thì ghi chưa đạt §5, không dùng số dòng JSONL thay cho kết quả eval.
