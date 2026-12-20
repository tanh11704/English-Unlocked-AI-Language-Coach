---
paths:
  - "backend/**/*.kt"
---
# Quy ước Kotlin

- Không dùng `!!`. Dùng kiểu non-null, `?:`, hoặc `requireNotNull(x) { "message" }`.
- Constructor injection với `private val`; không `@Autowired` field, không `lateinit` cho dependency.
- Public API trả `List`/`Map` bất biến, không lộ `MutableList`.
- Scope function tối đa một tầng; ưu tiên rõ ràng hơn ngắn gọn.
- Thời gian: inject `Clock`, không gọi `Instant.now()`; lưu `Instant`, chuyển múi giờ khi hiển thị.
- Lỗi nghiệp vụ: kế thừa `DomainException` với `errorCode` khớp `api/API_SPEC.yaml`; API trả RFC 9457 Problem Details. Không bắt `Exception` chung chung.
- `@Transactional` chỉ trên hàm public của use case ở tầng application.
- Đặt tên: `XxxUseCase` (port in), `XxxService` (hiện thực), `XxxPolicy`/`XxxCalculator` (domain), `XxxRepository` (port out).
- Test: JUnit 5 + Kotest assertions + MockK. Tên test `` `should <kết quả> when <điều kiện>` ``.
