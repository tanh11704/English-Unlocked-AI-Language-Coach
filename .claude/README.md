# Claude Code · English Unlocked

Mở terminal ở gốc repo. Cần Python 3, Git, mise và toolchain trong mise.toml. Chạy `mise install` để dùng `ktlint`, `shellcheck` và `jq` (và có thể chạy lệnh thống nhất qua root `Makefile`: `make help`, `make gen`, `make shell-lint`, `make check-ci`, `make verify`). Phiên bản engine được pin ở `versions.ktlint` trong gradle/libs.versions.toml và phải bằng `ktlint` trong mise.toml. Khi đổi, sửa cả hai nơi; test_workflow.py sẽ báo nếu lệch. Web cần pnpm install trong apps/web. Swift cần Xcode có xcrun swift-format. Kiểm tra file .claude/settings.json và .mcp.json trước khi tin cậy workspace.

1. Chạy `python3 .claude/hooks/test_guard.py`, sau đó `claude`. Xem /memory, /hooks, /permissions và /agents để xác nhận import, bốn hook, english-teacher và reviewer.
2. Phê duyệt server atlassian của dự án và dùng /mcp để đăng nhập OAuth bằng tài khoản có quyền đọc EUALC và ENGLISH. Không lưu token trong repo. Nếu đã có kết nối tương đương, chỉ bật một server. [Hướng dẫn MCP v2](https://support.atlassian.com/atlassian-ai-gateway/docs/how-to-upgrade-from-atlassian-mcp-v1-to-atlassian-mcp-v2).
3. Chạy `python3 -m unittest discover -s .claude/hooks -p 'test_*.py'` để kiểm tra hook và cấu trúc workflow.

## Từ story đến PR
1. `/story EUALC-<số>` gọi english-teacher trước khi đề xuất giải pháp. Xem [mẫu kế hoạch](skills/story/plan.md). Người dùng duyệt mục tiêu và phạm vi.
2. `/tdd EUALC-<số> AC-1` chạy test đỏ và dừng để duyệt, sau đó thực hiện Green và Refactor. Lặp từng hành vi. /new-module và /new-prompt dùng cùng quy trình. Với UI dùng /learning-ux.
3. `/verify EUALC-<số>` gửi kế hoạch, bằng chứng TDD và diff đã lọc cho reviewer. Khi đổi phiên, cung cấp lại kế hoạch và log nếu thiếu.

Ví dụ với bài chào hỏi A0, nếu mục tiêu là giới thiệu tên, cả “I'm Linh” và “My name is Linh” đều đạt. “Hello” mới chỉ chào hỏi. Test đầu có thể tái hiện lỗi từ chối biến thể thứ hai. Chất lượng lời gợi ý cho người học cần đánh giá riêng.

Đây là hướng dẫn cho agent. Hook chặn sửa vùng bảo vệ, format file vừa sửa và compile code main backend. Hook không chạy test, không chứng minh thứ tự viết code hay tự phê duyệt kế hoạch.

## Phạm vi tự động
- PreToolUse chặn công cụ sửa file ngoài repo, .env*, ADR, vector và migration db/migration đã có trong HEAD (kể cả commit local). Chỉ thêm migration mới. Dùng chế độ quyền mặc định. Xem /permissions để kiểm tra các quyền kế thừa. Chỉ cấp trước một số lệnh Git chỉ đọc, test_guard.py, các lệnh `make` an toàn (`help`, `gen`, `gen-openapi`, `gen-web`, `shell-lint`, `check-ci`, `backend-lint`, `web-lint`, `web-test`) và đúng các lệnh Gradle test/compile đang dùng; mỗi module mới cần thêm entry riêng. `git commit` nằm trong deny, người dùng tự commit. Không duyệt lệnh shell hoặc MCP ghi vào vùng bảo vệ. Hook file không phải sandbox cho shell hay dịch vụ ngoài.
- PostToolUse chạy `mise exec -- ktlint -F`, `eslint --fix` (bỏ qua `apps/web/src/api/generated/` do Orval sinh), `xcrun swift-format` hoặc `mise exec -- shellcheck` (cho `*.sh`) trên đúng file vừa sửa. Đọc lại file sau định dạng. Nếu thiếu công cụ, hook cảnh báo và bỏ qua, không tự cài đặt.
- SessionStart ghi dấu nội dung code main backend, build và contract đang thay đổi vào `claude-stop-<hash phiên>.json` trong thư mục Git riêng của worktree. Cache chứa đường dẫn và hash, được dọn sau 30 ngày khi mở phiên khác. /clear không đặt lại mốc. Khi lệnh lỗi, hook gửi tối đa 2000 ký tự cuối của log vào stderr và systemMessage. Chỉ dùng dữ liệu test giả lập.
- Stop so sánh với đầu phiên hoặc lần compile gần nhất, kể cả file chưa track. Chỉ compile, không chạy test: `:<module>:classes` và `:app:classes` khi đổi `.kt`, `.kts` hoặc `.java` ngoài `src/test`, hoặc `classes` cho mọi project khi đổi build chung hay `api/API_SPEC.yaml` (không kích hoạt khi chỉ sửa `api/docs/`). Sửa riêng `src/test`, `.sql` hoặc `.yaml` không kích hoạt Stop, vì test ở bước Red thường chưa compile được. Không chạy lại nếu nội dung giữ nguyên, kể cả sau lỗi compile. Lỗi được báo nhưng không ép thêm lượt. Nếu thiếu cache đầu phiên, Stop xét mọi thay đổi liên quan.
- Test module chạy trong /tdd. Toàn bộ test backend chạy đúng một lần trong /verify. Stop không thay thế test đỏ theo AC, /verify, CI hay kiểm thử UI. Compile đạt không phải bằng chứng test đạt.
- Thiết lập riêng đặt ở .claude/settings.local.json. Khi đổi hook, mở lại phiên và kiểm tra /hooks. Tham khảo [Claude Code hooks](https://code.claude.com/docs/en/hooks).

## Quy trình TDD và phê duyệt

```mermaid
flowchart TD
    S[Đọc story và AC] --> E[english-teacher đánh giá]
    E --> P[Lập kế hoạch kỹ thuật]
    P --> D{Duyệt kế hoạch?}
    D -->|Cần sửa| P
    D -->|Đồng ý| R[Red theo AC hoặc nhóm đã chọn]
    R --> A{Duyệt test đỏ?}
    A -->|Sửa test| R
    A -->|Hiểu sai AC| E
    A -->|Đồng ý| G[Green]
    G -->|Test còn đỏ| G
    G -->|Test đạt| F[Refactor và kiểm tra liên quan]
    F -->|Hỏng hành vi| G
    F -->|Đạt| C{Còn AC?}
    C -->|Có| R
    C -->|Hết| T{Hồi quy toàn phạm vi đạt?}
    T -->|Lỗi refactor| F
    T -->|Lỗi logic| G
    T -->|Đạt| V{Reviewer và DoD}
    V -->|Sai mục tiêu học hoặc AC| E
    V -->|Sai thiết kế| P
    V -->|Thiếu test hoặc lỗi hành vi| R
    V -->|Đạt| B[Sẵn sàng cho PR]
    B --> U[Người dùng tự commit]
    U --> Q{Người dùng duyệt push?}
    Q -->|Chưa| W[Dừng và giữ commit]
    Q -->|Có| X[Chỉ thực hiện thao tác được duyệt]
```

Mặc định duyệt từng Red. Nếu người dùng chọn duyệt theo nhóm khi planning, nhóm các AC nhỏ cùng một hành vi, ví dụ hai biến thể giới thiệu tên. Chạy và trình kết quả riêng từng test trước khi duyệt chung. Không mở rộng quyền duyệt sang nhóm khác.
