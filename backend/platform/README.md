# Platform · EUALC-16

## Thời gian

Inject `java.time.Clock` và gọi `clock.instant()`. Bean mặc định dùng UTC.
Dùng `Clock.fixed()` để tái hiện thời điểm trong test.
[ClockArchitectureTest](../app/src/test/kotlin/com/englishunlocked/architecture/ClockArchitectureTest.kt) kiểm tra bytecode production và một fixture vi phạm.

## Lỗi HTTP

Khai báo mã mới trong [OpenAPI](../../api/API_SPEC.yaml) trước khi thêm exception.
Thông báo của `DomainException` được trả cho client nên chỉ dùng nội dung an toàn.
`ProblemDetailsHandler` giữ HTTP status và header của Spring MVC, trả thông báo chung cho lỗi request và lỗi hệ thống.

Status theo lớp cha của `DomainException`: `BadRequestException` 400, `UnauthorizedException` 401, `ForbiddenException` 403, `NotFoundException` 404, `ConflictException` 409, `TooManyRequestsException` 429 (header `Retry-After` làm tròn lên theo giây), còn lại 422.
`DomainException.properties` được thêm vào body (ví dụ `remainingAttempts`); chỉ đặt giá trị an toàn và đã khai báo trong OpenAPI.

## Log và trace

[application.yml](../app/src/main/resources/application.yml) cấu hình console JSON.
`SafeJsonFormatter` ghi thời gian UTC, level, logger, message và tên lớp exception nếu có.
Chỉ lấy `traceId` và `spanId` từ MDC khi có trace. Log khởi động có thể thiếu hai trường này.
Không ghi stack trace hoặc các trường MDC khác vào console.

`PiiMasker` che email thông thường và số điện thoại bắt đầu bằng 0 hoặc + trong message.
Chỉ ghi metadata vận hành. Không truyền token, mật khẩu, audio, CV, JD, bài làm hoặc hội thoại vào logger.
Masking theo mẫu không thể nhận diện mọi dữ liệu cá nhân.

Micrometer Tracing dùng OpenTelemetry và tiếp nhận W3C `traceparent`.
Mặc định tắt xuất OTLP. Để gửi trace tới collector đã cấu hình, đặt
`MANAGEMENT_TRACING_EXPORT_OTLP_ENABLED=true` và
`MANAGEMENT_OPENTELEMETRY_TRACING_EXPORT_OTLP_ENDPOINT` bằng URL HTTP nhận trace.
[ObservabilityTest](../app/src/test/kotlin/com/englishunlocked/configuration/ObservabilityTest.kt) dùng HTTP loopback và dữ liệu giả, không cần collector.

## Transactional outbox · EUALC-18

Phát `EnqueueEvent` trong transaction của use case. Module nhận triển khai
`OutboxHandler` với ID ổn định để chống xử lý trùng. Xem
[luồng phát, nhận và giới hạn transaction](../../docs/specs/EUALC-18.md).

## Feature flags · EUALC-19

Inject [FeatureFlags](src/main/kotlin/com/englishunlocked/platform/flags/FeatureFlags.kt)
để đọc cấu hình chung. [Migration](../app/src/main/resources/db/migration/V202612250002__feature_flags.sql)
chỉ thêm khóa còn thiếu trong [infra.feature_flag](../../docs/specs/EUALC-15.md#infrafeature_flag).

| Hàm | Khóa | Giá trị JSON mặc định |
|---|---|---|
| `enabled(key)` | `flex_talk.voice`, `shadowing.audio_upload`, `realtime.enabled` | `false` |
| `pronunciationProvider()` | `pron.provider` | `"none"` hoặc đặt thành `"azure"` |

Redis lưu JSON tại `feature_flag:<key>` trong 60 giây. Đọc trúng cache không gia hạn TTL.
Nếu cache thiếu, sai định dạng hoặc Redis lỗi, service đọc PostgreSQL.
Trong transaction Spring, service chỉ ghi Redis sau khi commit thành công. Rollback bỏ qua lần ghi này.
Ngoài transaction, service thử ghi cache ngay sau khi kiểm tra giá trị.
Khi đọc hụt, `SET NX` chỉ ghi nếu khóa vẫn trống. Nếu giá trị sai định dạng,
script Lua chỉ thay thế khi Redis vẫn chứa đúng giá trị lỗi đã đọc.
Cả hai cách đều giữ nguyên TTL của giá trị do tiến trình khác vừa ghi.
Redis là cache tùy chọn nên `/actuator/health` không kiểm tra Redis. PostgreSQL vẫn được kiểm tra.
Giá trị sai kiểu hoặc provider ngoài danh sách trong PostgreSQL gây `IllegalArgumentException`.
Khi đổi cấu hình, cập nhật cả `updated_at` và xóa khóa Redis sau commit nếu cần áp dụng ngay.
