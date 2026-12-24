# ADR-010 · Clean Architecture trong từng module

- Trạng thái: Đã chấp nhận
- Cập nhật: 20/12/2026

## Bối cảnh
Quy tắc nghiệp vụ như mastery và lịch ôn cần test nhanh, không phụ thuộc framework. AI agent cũng cần một cấu trúc cố định để viết code nhất quán.

## Quyết định
Mỗi module có bốn tầng với chiều phụ thuộc `presentation → application → domain ← infrastructure`.

| Package | Trách nhiệm |
|---|---|
| `domain` | Kotlin thuần, giữ quy tắc và bất biến |
| `application` | Use case, port và transaction |
| `infrastructure` | Database, mail, AI và client ngoài |
| `presentation` | Controller hiện thực interface sinh từ OpenAPI |

`api` là cửa công khai cho module khác, không phải một tầng.

## Hệ quả
- Test domain không cần Spring hoặc database.
- Có thêm port và mapping, kể cả với chức năng đơn giản.
- Module mới theo mẫu [identity](../../backend/modules/identity/README.md).
- Chiều phụ thuộc được test tự động, xem [ADR-013](ADR-013-architecture-tests.md).
