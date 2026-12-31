# EUALC-35 · Kiểm soát chi phí AI

[Jira](https://tanh11704.atlassian.net/browse/EUALC-35) và [Backlog US-ADM-02](https://tanh11704.atlassian.net/wiki/spaces/ENGLISH/pages/65961) ghi “vượt 100%”. [SRS FR-ADM-02](https://tanh11704.atlassian.net/wiki/spaces/ENGLISH/pages/66122) và [AI Architecture](https://tanh11704.atlassian.net/wiki/spaces/ENGLISH/pages/164045) ghi “100%”. Người dùng đã duyệt phương án A. Giữ model gốc khi tổng chi phí bằng hạn mức. Chuyển khi tổng lớn hơn hạn mức. Ghi lại khác biệt này trong PR.

## Thiết kế dữ liệu

Theo [Database Design](https://tanh11704.atlassian.net/wiki/spaces/ENGLISH/pages/131106), module ai-gateway sở hữu cả hai bảng trong schema ai.

- ai.budget có id UUID, scope GLOBAL với scope_ref null hoặc USER với scope_ref là UUID dạng chuỗi chuẩn, period DAILY hoặc MONTHLY, limit_usd numeric(10,2) không âm và warn_pct mặc định 80. Mỗi phạm vi và kỳ có một cấu hình. TASK, cảnh báo và voice realtime nằm ngoài AC.
- ai.ai_usage_log tiếp tục ghi chi phí theo model thực dùng. Thêm index created_at cho tổng toàn hệ thống. Kỳ tính theo lịch UTC, từ đầu kỳ đến thời điểm kiểm tra do PostgreSQL cung cấp. Chỉ tính chi phí đã ghi nhận. Các lượt đồng thời có thể cùng vượt hạn mức trước khi ghi usage.
- ai.ai_model_config.degrade_to chứa tên task đích đang bật. Chỉ chuyển một lần, giữ task và prompt gốc. Router loại đích trùng model và provider (provider không phân biệt hoa thường). Cả hai đơn giá input và output phải không tăng và ít nhất một đơn giá phải giảm.
- ai.budget_audit lưu id UUID, budget_id, task, from_model, to_model, reason BUDGET_EXCEEDED, spent_usd, limit_usd và created_at UTC. Ghi một dòng trước khi gọi model thay thế. Nếu nhiều hạn mức cùng bị vượt, chọn USER trước GLOBAL, DAILY trước MONTHLY để ghi lý do. Không lưu nội dung hay user ID trong audit.

Theo đánh giá english-teacher, cần giữ kiểm tra JSON Schema và phân biệt sự cố AI với lỗi của người học. Kiểm thử tự động không đánh giá chất lượng ngữ pháp của model.

## Bằng chứng TDD · AC duy nhất

Chạy `mise exec -- ./gradlew :modules:ai-gateway:test --tests '*BudgetGuardIntegrationTest'` với PostgreSQL Testcontainers. Baseline 29 test đạt. Từng test Red cũng được chạy riêng bằng bộ lọc `*BudgetGuardIntegrationTest.<tên test>`. Green đạt 9/9. Sau khi bỏ DDL tạm trong fixture, rút gọn nhánh chọn model và định dạng SQL, chạy lại cùng lớp đạt 9/9.

| Test | Red quan sát được | Green và sau refactor |
|---|---|---|
| migratesBudgetAndAudit | Thiếu cả hai bảng | Có đủ hai bảng |
| switchesOnlyAfterCrossingGlobalMonthlyLimit | Cả ba lượt đều primary | primary, primary, cheap |
| isolatesDailySpendByUser | Cả hai lượt đều primary | primary, cheap |
| restoresPrimaryAfterDailyReset | Lượt đầu vẫn primary | cheap, primary |
| restoresPrimaryAfterMonthlyReset | Lượt đầu vẫn primary | cheap, primary |
| stopsWhenTargetIsMissing | Gọi primary | Không gọi provider, trả null |
| stopsWhenTargetIsDisabled | Gọi primary | Không gọi provider, trả null |
| auditsOnlyDegradedCallsWithoutLearnerContent | Không có audit | Một audit đúng model và lý do, không có bài làm |
| rejectsInvalidDegradedOutput | invalid_output ở primary | Từ chối output sai ở cheap |

Test sử dụng adapter giả. Chưa đánh giá thủ công phản hồi bằng model thật.

## Hồi quy sau review

Người dùng duyệt bảy test Red và quy tắc giá. Chạy riêng từng test bằng `mise exec -- ./gradlew :modules:ai-gateway:test --tests '*BudgetGuardIntegrationTest.<tên test>'`. Cả tám test đều đạt sau Green. Test sửa output đã đạt từ đầu, nên giữ nguyên xử lý userId.

| Test | Trước sửa | Sau sửa |
|---|---|---|
| stopsEvaluationBeforeComparingDifferentModels | Gọi cả primary và cheap | Dừng sau primary, không ghi audit |
| includesRecordedSpendWhenJvmClockLagsDatabase | Bỏ sót 2 USD khi JVM chậm 2 giây | Tính đủ 2 USD theo PostgreSQL |
| rejectsSameModelWithDifferentProviderCasing | Gọi lại primary | Dừng, không ghi audit |
| rejectsMoreExpensiveTarget | Gọi model đắt hơn | Dừng, không ghi audit |
| rejectsEqualRates | Gọi model ngang giá | Dừng, không ghi audit |
| rejectsLowerInputButHigherOutputRate | Gọi model tăng giá output | Dừng, không ghi audit |
| rejectsHigherInputButLowerOutputRate | Gọi model tăng giá input | Dừng, không ghi audit |
| degradesRepairWhenFirstAttemptCrossesUserLimit | Đạt từ đầu | Giữ userId, audit OUTPUT_REPAIR và ghi usage theo model thay thế |

Sau refactor, gateway và runner dùng chung hàm đọc đơn giá. [TokenRatesTest](../../backend/modules/ai-gateway/src/test/kotlin/com/englishunlocked/aigateway/TokenRatesTest.kt) kiểm tra cả hai trường hợp một giá giảm, một giá giữ nguyên và từ chối giá âm. [Quy trình đánh giá](../../evaluation/README.md) kiểm tra tính nhất quán của provider, model và params trước khi gọi. Database cung cấp mốc tính ngân sách. Đồng hồ JVM chỉ dùng để chẩn đoán độ lệch.
