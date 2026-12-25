# EUALC-18 · Transactional outbox

Theo [Database Design](https://tanh11704.atlassian.net/wiki/spaces/ENGLISH/pages/131106)
và [ADR-006](../adr/ADR-006-domain-events-outbox.md), giữ nguyên
`infra.outbox_event` và `infra.processed_event` từ V1.
Flyway tạo các bảng kỹ thuật `infra.jobrunr_*` cho lịch, trạng thái job,
worker và metadata bằng SQL do JobRunr 9.1.1 sinh cho PostgreSQL với prefix
`infra.`. Tắt tự tạo bảng và dashboard. Job định kỳ không nhận payload
của người học làm tham số.

## Phát event

Trong transaction của use case, gọi `ApplicationEventPublisher.publishEvent(EnqueueEvent(event))`.
Listener đồng bộ yêu cầu transaction hiện hữu và ghi payload JSON vào outbox.
JobRunr chạy mỗi 5 giây, lấy tối đa 50 event mỗi lượt. Mỗi event dùng
một transaction và khóa hàng bằng `FOR UPDATE SKIP LOCKED`. Chỉ cập nhật
`published_at` sau khi listener đồng bộ hoàn tất. Nếu listener ném lỗi,
transaction rollback và event vẫn chờ phát. Không ghi payload vào log.

Khi nâng JobRunr, so sánh SQL từ `DatabaseSqlMigrationFileProvider postgres infra.`
với migration hiện tại và thêm migration Flyway cho phần thay đổi.

## Nhận event

Đăng ký Spring bean triển khai `OutboxHandler` với `eventType` và
`handlerId` ổn định. Dùng tên có tiền tố module, ví dụ `analytics.record-usage`.
Giữ nguyên ID khi đổi tên class để tránh chạy lại trên event đã xử lý.
Listener Spring trực tiếp trên `OutboxEvent` không đi qua cơ chế chống trùng.

Dispatcher xử lý đồng bộ theo thứ tự ID. Mỗi handler chỉ chạy khi PostgreSQL
chèn được khóa `(event_id, handler)` vào `infra.processed_event`. Bản phát
đồng thời chờ transaction đang giữ khóa rồi bỏ qua nếu transaction đó commit.
Việc ghi dấu, thay đổi dữ liệu của các handler và cập nhật `published_at`
cùng commit hoặc rollback. Khi có lỗi, cần để exception truyền ra ngoài.
Không dùng transaction độc lập hoặc I/O ngoài DB trong handler nếu cần
bảo đảm này. Một event lỗi liên tục có thể trì hoãn các event phía sau.

Nếu không có handler phù hợp, poller vẫn đánh dấu event đã phát.
Đăng ký handler trước khi bật producer nếu cần nhận đầy đủ event.

## Kiểm thử

Từ root chạy `mise exec -- ./gradlew :app:test --tests '*TransactionalOutboxIT' --tests '*IdempotentHandlerIT'`
với Docker để kiểm tra commit, rollback, JobRunr và phát trùng trên PostgreSQL.
