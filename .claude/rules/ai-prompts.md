---
paths:
  - "prompts/**"
  - "evaluation/**"
  - "backend/modules/ai-gateway/**"
  - "backend/modules/*/src/main/kotlin/**/infrastructure/ai/**"
---
# AI & prompt

Áp dụng [AGENTS.md](../../AGENTS.md) §3 (chọn model), §5 (prompt, dữ liệu người dùng, eval) và §9. Riêng các file trong phạm vi này:

- Khi lưu kết quả AI, ghi prompt_version và schema_version cùng output.
