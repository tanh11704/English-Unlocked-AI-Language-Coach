@AGENTS.md

# Claude Code · chạy từ gốc
- `/story EUALC-<số>` gọi subagent `english-teacher` trước khi chốt kế hoạch. Yêu cầu trực tiếp cũng phải qua bước này.
- Sau duyệt, dùng `/tdd EUALC-<số> AC-1` cho từng hành vi. Với module hoặc prompt mới, `/new-module vocabulary` và `/new-prompt tutor v1` tuân thủ cùng chu trình.
- `/learning-ux` rà soát trải nghiệm. `/verify EUALC-<số>` kiểm tra diff với reviewer.
- Lệnh thống nhất qua root `Makefile`: `make help`, `make infra-up`, `make backend-run`, `make gen`, `make shell-lint`, `make check-ci`, `make verify`, `make ios-ci`.
- Hoặc gọi trực tiếp: `mise exec -- ./gradlew :modules:identity:test :app:test`, `mise exec -- ./gradlew build`, `mise exec -- pnpm --dir apps/web dev`.
- Sau mỗi lần sửa Kotlin, Swift hoặc TS/TSX, đọc lại file vì hook có thể đã format (riêng `apps/web/src/api/generated/` được bỏ qua; file `*.sh` được `PostToolUse` kiểm bằng `shellcheck`). Stop chỉ compile code main và chỉ cảnh báo. Test chạy trong /tdd và /verify, luôn kiểm tra kết quả trước khi báo đạt.
- Xem .claude/README.md để bật MCP và kiểm tra hook.
