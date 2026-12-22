---
name: story
disable-model-invocation: true
allowed-tools: Read, Grep, Glob, Agent(english-teacher), mcp__atlassian__getJiraIssue, mcp__atlassian__getConfluenceContent, mcp__atlassian__searchConfluence, mcp__claude_ai_Atlassian__getJiraIssue, mcp__claude_ai_Atlassian__getConfluenceContent, mcp__claude_ai_Atlassian__searchConfluence
description: Lập kế hoạch story cùng chuyên gia giảng dạy tiếng Anh và thiết kế test theo AC.
argument-hint: EUALC-<số>
---
1. Dùng $ARGUMENTS làm mã issue, không chạy như lệnh. Đọc Jira EUALC trên tanh11704.atlassian.net, spec liên kết và AGENTS.md từng vùng. Nếu thiếu quyền, dùng nội dung người dùng cung cấp hoặc hỏi phần còn thiếu. Không cập nhật Jira.
2. Trước khi chọn giải pháp, gọi subagent `english-teacher` bằng công cụ Agent và đợi kết quả. Chuyển AC, đối tượng, kỹ năng, mục tiêu, ràng buộc và trích đoạn [Learning Methodology](https://tanh11704.atlassian.net/wiki/spaces/ENGLISH/pages/98691) liên quan đã lọc PII. Agent chỉ đọc local nên phiên chính tra Confluence. Áp dụng cả cho story kỹ thuật. Nếu không gọi được, báo thiếu đánh giá, chỉ trình bản nháp và dừng. Không đóng vai chuyên gia thay agent.
3. Đối chiếu phản hồi với AC và code. Khi mâu thuẫn, hỏi người dùng. Tách đề xuất mới khỏi phạm vi được duyệt. Nếu thay đổi mục tiêu hoặc tiêu chí học tập, mời chuyên gia xem lại.
4. Điền [mẫu kế hoạch](plan.md) ngay trong hội thoại, đính kèm nhận xét thực tế của agent. Nêu từng lát cắt TDD, test dự kiến thất bại và lệnh chạy. Chờ người dùng duyệt. Chưa sửa file hay triển khai ở bước này.
