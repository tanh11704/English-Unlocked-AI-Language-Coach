# ADR-012 · Monorepo là nguồn sự thật của tài liệu

- Trạng thái: Đã chấp nhận, đang chuyển tiếp
- Cập nhật: 24/12/2026

## Bối cảnh
Tài liệu trên Confluence, ticket Jira và code đã lệch nhau khi đổi stack. AI agent đọc tài liệu cũ sẽ viết code sai.

## Quyết định
Backend, web, iOS, contract, prompt và tài liệu nằm trong một repository. Bản gốc của tài liệu nằm trong repo và thay đổi cùng PR với code. Confluence là bản đọc.

Trong giai đoạn chuyển tiếp:

- Tài liệu đã có trong repo: bản trong repo là bản gốc.
- Tài liệu chưa có trong repo, như PRD, SRS, Learning Methodology và Database Design: Confluence vẫn là bản gốc.
- Khi chuyển một tài liệu vào repo, đánh dấu trang Confluence là bản đọc trong cùng đợt.

## Hệ quả
- Một commit cho biết code và tài liệu tại cùng thời điểm.
- Sửa bản đọc trên Confluence không làm đổi quy định. Phải sửa trong repo trước.
- Việc đồng bộ sang Confluence đang làm thủ công nên vẫn có thể trễ.
- Nếu tài liệu và code mâu thuẫn, dừng lại và hỏi theo [AGENTS.md](../../AGENTS.md) §1.
