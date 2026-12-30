# ADR-011 · OpenAPI code-first bằng SpringDoc 3.x

- Trạng thái: Đã chấp nhận (cập nhật từ contract-first ngày 30/12/2026)
- Cập nhật: 30/12/2026

## Bối cảnh
Backend, web và iOS dùng ba ngôn ngữ khác nhau. Trước đây dự án duy trì tay `api/API_SPEC.yaml` rồi sinh interface Kotlin qua `backend/api-contract` (`openapi-generator`). Khi số endpoint tăng, việc viết tay YAML và giữ đồng bộ với DTO/controller tốn công và dễ trùng lặp.

## Quyết định
Controller và DTO Spring Boot là nguồn sự thật của HTTP API. **SpringDoc 3.x** (`springdoc-openapi-starter-webmvc-ui`, tương thích Spring Boot 4 / Jackson 3) tự sinh [API_SPEC.yaml](../../api/API_SPEC.yaml) chuẩn OpenAPI 3.0 qua task Gradle `:app:generateOpenApiSpec` (`make gen-openapi`, không cần DB/Docker). Swagger UI và `/v3/api-docs` chỉ bật ở profile `local`/`dev`, tắt ở mặc định và `prod`. Bản xem tĩnh (read-only) được xuất bản lên GitHub Pages qua `.github/workflows/openapi-pages.yml` và `api/docs/index.html`.

| Nơi dùng | Công cụ |
|---|---|
| Backend | SpringDoc 3.x + `swagger-annotations` sinh `api/API_SPEC.yaml` từ controller/DTO (`OpenApiConfig` giữ `servers: [{url: /}]`, tự suy `required` từ non-nullable Kotlin, giữ thứ tự constructor, bỏ `format: int32` và `nullable: true`) |
| Web | Orval (`client: 'react-query'`, `httpClient: 'fetch'`) + `customFetch` mutator sinh types, fetch functions và TanStack Query hooks vào `apps/web/src/api/generated/` |
| iOS | `swift-openapi-generator` (build-tool plugin của Apple) sinh client từ symlink `openapi.yaml` trỏ tới `api/API_SPEC.yaml` |

## Hệ quả
- ArchUnit C1–C3 yêu cầu mọi controller có `@Tag`, mọi handler có `@Operation(operationId)` và `operationId` duy nhất toàn cục.
- `OpenApiSpecSyncTest` (C4) chặn PR nếu `api/API_SPEC.yaml` lệch đầu ra live `/v3/api-docs.yaml`.
- CI vẫn dùng `oasdiff` để làm đỏ PR có thay đổi phá vỡ tương thích, trừ khi có nhãn `breaking-change-approved`.
- Không sửa tay `api/API_SPEC.yaml` hoặc code sinh ra ở `apps/web/src/api/generated/`.
- Các trường như rating, `reviewedAt` và `due` phải giữ cùng ý nghĩa trên mọi client và ghi rõ trong `@Schema`/`@Operation`.
