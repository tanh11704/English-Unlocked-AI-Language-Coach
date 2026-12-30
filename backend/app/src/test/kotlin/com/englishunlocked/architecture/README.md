# Architecture & Module Boundary Tests

Thư mục này chứa các test khoá kiến trúc chạy trong `./gradlew check`:

- `ArchitectureTest.kt` (Konsist): kiểm tra chiều phụ thuộc 4 tầng bên trong mỗi module (`presentation → application → domain ← infrastructure`) và cô lập `domain`.
- `ModularityTest.kt` (Spring Modulith): kiểm tra ranh giới module bằng `ApplicationModules.of(...).verify()` (bắt chu trình **R6** và truy cập nội bộ ngoài `@NamedInterface("api")`), đồng thời sinh sơ đồ PlantUML vào `build/spring-modulith-docs/`.
- `ModuleBoundaryTest.kt` & `ModuleBoundaryRules.kt` (ArchUnit):
  - **R1**: Module A chỉ được dùng `..b.api..` (gồm `api.events`) của module B.
  - **R2**: Code jOOQ sinh cho schema của module B chỉ được dùng trong `b.infrastructure`.
  - **R3**: `srs` không phụ thuộc `ai-gateway` (kể cả `ai-gateway.api`).
  - **R4**: `ai-gateway` chỉ phụ thuộc `platform` và thư viện ngoài, không phụ thuộc module nghiệp vụ.
  - **R5**: `analytics`, `gamification`, `notification` chỉ consume `*.api.events` của module khác, và không module nào phụ thuộc ngược lại chúng.
- `ModuleBoundaryNegativeTest.kt` + `fixtures/`: test âm chứng minh từng luật **R1–R5** ném `AssertionError` khi bị vi phạm.
- `LayerRules.kt` (ArchUnit, đọc bytecode nên bắt cả tên đầy đủ và annotation, không chỉ `import`), dùng chung cho `ArchitectureTest.kt` và `LayerRulesNegativeTest.kt` + `fixtures/layers/`:
  - **L1**: `domain` không phụ thuộc Spring, jOOQ, Jakarta, Jackson. Fixture jOOQ dùng kiểu thay thế `org.jooq.fixtures.FakeJooqQuery` vì `:app` không có jOOQ trên classpath.
  - **L2**: `application` không phụ thuộc `infrastructure` hoặc `presentation`.
  - **L3**: `domain` không phụ thuộc `application`, `infrastructure` hoặc `presentation`.
- `ContractRules.kt` (ArchUnit), kiểm tra trong `ContractRulesTest.kt` và test âm `ContractRulesNegativeTest.kt` + `fixtures/contract/`. "Controller" là mọi class có meta-annotation `@Controller` (`@RestController`, hoặc `@Controller` + `@ResponseBody`):
  - **C1**: Mọi controller khai báo `@Tag(name = "...")` khác rỗng.
  - **C2**: Mọi handler method (`@RequestMapping`/`@GetMapping`/...) khai báo `@Operation(operationId = "...")` khác rỗng.
  - **C3**: Tất cả `operationId` trên toàn bộ controller là duy nhất để Orval và `swift-openapi-generator` không xung đột.
- `OpenApiSpecSyncTest.kt` (**C4**): khởi động SpringDoc 3.x không cần DB (loại trừ `com.englishunlocked.architecture.fixtures`) và đối chiếu `/v3/api-docs.yaml` khớp từng dòng với `api/API_SPEC.yaml`.

## Khi thêm module mới (`backend/modules/<name>`)
1. Tạo `src/main/java/com/englishunlocked/<module>/package-info.java` với `@ApplicationModule(allowedDependencies = {"platform", "contract", ...})`.
2. Tạo `src/main/java/com/englishunlocked/<module>/api/package-info.java` với `@NamedInterface("api")` nếu module có public API cho module khác.
3. Chạy `mise exec -- ./gradlew check` để xác nhận cả Konsist, Spring Modulith và ArchUnit đều xanh.
