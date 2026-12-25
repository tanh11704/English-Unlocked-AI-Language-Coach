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
