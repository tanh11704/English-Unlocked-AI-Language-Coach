# English Unlocked – AI Language Coach

Ứng dụng học tiếng Anh 4 kỹ năng. Người dùng MVP: người mới bắt đầu (A0–A1). Jira: `EUALC`.
Kotlin 2.x · Spring Boot 4.x · JVM 21 · PostgreSQL 16 + pgvector · Flyway · jOOQ + Spring Data JDBC (KHÔNG dùng JPA) · Next.js (`apps/web`) · Swift/SwiftUI (`apps/ios`).

## Lệnh
- DB/Redis/MinIO local: `docker compose -f infra/docker-compose.yml up -d`
- Build + test: `mise exec -- ./gradlew build`
- Chạy backend local: `SPRING_PROFILES_ACTIVE=local mise exec -- ./gradlew :app:bootRun`
- Test một module: `mise exec -- ./gradlew :modules:<name>:test`
- Format + lint: `mise exec -- ./gradlew ktlintFormat detekt`
- Eval prompt: `mise exec -- ./gradlew aiEval`
- Web: `cd apps/web && pnpm dev | pnpm test | pnpm lint`

## Kiến trúc – KHÔNG phá vỡ
- Modular monolith. Mỗi module `backend/modules/<name>/{domain,application,infrastructure,presentation,api}`. Chiều phụ thuộc: `presentation → application → domain ← infrastructure`. `api` là cửa công khai của module, không phải một tầng.
- Module khác chỉ gọi qua `<module>/api` hoặc domain event qua outbox. Không đọc bảng/repository/class nội bộ của module khác. Mỗi module một schema Postgres.
- `srs` không phụ thuộc `ai-gateway` (review phải chạy khi AI lỗi). Mọi lời gọi LLM/STT/TTS đi qua `ai-gateway`.
- LLM không bao giờ ghi thẳng DB: output → validate JSON Schema → domain quyết định lưu.
- Module mẫu: `backend/modules/identity`. Tạo module/use case mới thì bắt chước cấu trúc và cách đặt tên của nó.

## Contract & tài liệu
- API contract-first: sửa `api/API_SPEC.yaml` trước, sinh lại code/client, rồi mới implement.
- Quyết định kiến trúc ở `docs/adr/`. Spec nghiệp vụ ở `docs/specs/`; đọc spec mà issue trỏ tới trước khi code.
- Code và tài liệu mâu thuẫn → dừng lại, hỏi mình, không tự chọn một bên.

## Quy trình mỗi issue
1. Đọc issue + spec, lập kế hoạch (file đổi, test, migration, API) và điểm chưa chắc. Dừng chờ duyệt.
2. Viết test từ Acceptance Criteria trước, chạy cho fail, rồi implement.
3. Trước khi báo xong: chạy `ktlintFormat detekt` và test liên quan; báo kết quả thật.
4. Nhánh `feat/EUALC-<số>-<mo-ta>`; commit Conventional Commits kèm `[EUALC-<số>]`. Không tự commit hay push khi chưa hỏi.

## Không được làm
- Không sửa test có sẵn, thêm `@Disabled`, hay tắt test kiến trúc để build xanh.
- Không sửa migration đã tồn tại, `docs/adr/**`, `tests/fsrs/vectors.json`.
- Không đổi thuật toán/tham số FSRS.
- Không thêm dependency mới khi chưa hỏi.
- Không đọc `.env*`, không log audio, bài viết, CV hay toàn bộ hội thoại.
