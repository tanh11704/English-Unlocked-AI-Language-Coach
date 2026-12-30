---
name: verify
disable-model-invocation: true
allowed-tools: Bash(mise exec -- ./gradlew test), Bash(make shell-lint), Bash(make check-ci), Bash(make gen-openapi), Bash(make gen-web), Bash(git diff --no-ext-diff --no-textconv *), Agent(reviewer)
description: Kiểm tra AC và DoD với reviewer độc lập
argument-hint: EUALC-<số>
---
Đọc AC của $ARGUMENTS hoặc dùng AC đã cung cấp. Kiểm tra git status, diff staged, unstaged và file mới được phép đọc. Với PR xem thêm diff từ merge-base với base đã xác nhận.
Đối chiếu kế hoạch có nhận xét của english-teacher, phê duyệt và bằng chứng Red → Green → Refactor từng AC. Chuyển bằng chứng đã lọc cho reviewer. Nếu thiếu lịch sử, ghi chưa kiểm chứng. Không suy ra Red từ diff hay phá code để tạo lại lỗi.
Khi diff chạm backend, build hoặc api/, chạy toàn bộ test backend đúng một lần bằng `mise exec -- ./gradlew test`, kể cả khi Stop đã compile hoặc dùng cache. Chạy kiểm tra theo AGENTS.md từng vùng thay đổi. Khi diff chạm controller/DTO hoặc `api/API_SPEC.yaml`, xác nhận `OpenApiSpecSyncTest` và `SpringDocProdDisabledTest` đạt và `api/API_SPEC.yaml` cùng `apps/web/src/api/generated/` đã đồng bộ qua `make gen-openapi` và `make gen-web` (không sửa tay code sinh). Khi diff chạm `*.sh`, `Makefile`, `mise.toml`, `.github/**` hoặc `api/docs/**`, chạy `make shell-lint` và `make check-ci`. Với cấu hình này chạy `python3 -m unittest discover -s .claude/hooks -p 'test_*.py'`. Kiểm tra git diff --check và git diff --cached --check.
Gọi subagent reviewer, cung cấp AC nguyên văn, diff đã lọc secret, file mới, số dòng và log kiểm tra đã che PII. Nếu thiếu reviewer, ghi rõ và tự đối chiếu. Báo từng AC và §8 dưới dạng đạt, lỗi, chưa kiểm chứng hoặc không áp dụng kèm lý do. Không commit.

Trước khi đọc nội dung, lọc theo tên file. Ví dụ cho working tree từ gốc repo (thêm --cached cho staged, dùng cùng bộ lọc cho diff PR và git ls-files --others --exclude-standard).
```sh
git diff --no-ext-diff --no-textconv -- . ':(exclude,icase,glob)**/.env*' ':(exclude,icase,glob)**/.env*/**' ':(exclude,icase,glob)**/*.pem' ':(exclude,icase)*secret*'
```
Không đọc file nhạy cảm bị loại. Kiểm tra cả tên cũ khi đổi tên. Che token, PII và thông tin xác thực còn sót trong diff, AC và log trước khi chuyển cho reviewer. Nếu không chắc, bỏ đoạn đó và ghi phạm vi chưa kiểm tra.

Phân loại phát hiện trước khi sửa. Sai mục tiêu học hoặc AC thì quay lại /story với english-teacher, sai thiết kế thì lập lại kế hoạch kỹ thuật. Thiếu test hoặc lỗi hành vi thì quay về /tdd. Lỗi hồi quy do tái cấu trúc thì sửa ở Refactor rồi chạy lại. Khi đạt, báo sẵn sàng cho PR và dừng. Người dùng tự commit vì `git commit` bị chặn trong settings. Chỉ push sau khi người dùng duyệt cụ thể thao tác đó.
