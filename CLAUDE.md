@AGENTS.md

# Claude Code · chạy từ gốc
- `/story EUALC-123` gọi subagent `english-teacher` trước khi chốt kế hoạch. Yêu cầu trực tiếp cũng phải qua bước này.
- Sau duyệt, dùng `/tdd EUALC-123 AC-1` cho từng hành vi. Với module hoặc prompt mới, `/new-module vocabulary` và `/new-prompt tutor v1` tuân thủ cùng chu trình.
- `/learning-ux` rà soát trải nghiệm. `/verify EUALC-123` kiểm tra diff với reviewer.
- `docker compose -f infra/docker-compose.yml up -d`
- `SPRING_PROFILES_ACTIVE=local mise exec -- ./gradlew :app:bootRun`
- `mise exec -- ./gradlew :modules:identity:test :app:test` hoặc `mise exec -- ./gradlew build`
- `mise exec -- pnpm --dir apps/web dev`
- Sau mỗi lần sửa Kotlin, Swift hoặc TS/TSX, đọc lại file vì hook có thể đã format. Stop chỉ cảnh báo, luôn kiểm tra kết quả trước khi báo đạt.
- Xem .claude/README.md để bật MCP và kiểm tra hook.
