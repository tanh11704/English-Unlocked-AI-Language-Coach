---
paths:
  - "backend/modules/*/src/main/kotlin/**/domain/**/*.kt"
---
# Tầng Domain

- Không import `org.springframework..`, `org.jooq..`, `com.fasterxml..`, `tools.jackson..`, `jakarta..` hay package của module khác. Chỉ Kotlin stdlib và JDK (`java.time`, `java.util.UUID`).
- ID là `@JvmInline value class` (`CardId`, `UserId`), không truyền `UUID` trần.
- Value object kiểm tra bất biến trong `init { require(...) { "message" } }`.
- Trạng thái hữu hạn dùng `sealed interface`; `when` exhaustive, không nhánh `else` thừa.
- Entity bất biến: `data class` + hàm trả bản mới (`card.withState(next)`), không `var` public.
- Domain event là `data class`, aggregate thu thập; tầng application ghi vào outbox cùng transaction.
- Không phụ thuộc coroutines.
