# Quyết định kiến trúc (ADR)

Mỗi file ghi một quyết định gồm bối cảnh, quyết định và hệ quả. Phiên bản thư viện chính xác nằm ở [libs.versions.toml](../../gradle/libs.versions.toml) và [mise.toml](../../mise.toml).

| ADR | Quyết định | Cập nhật |
|---|---|---|
| [001](ADR-001-modular-monolith.md) | Modular monolith | 28/11/2026 |
| [002](ADR-002-kotlin-spring-boot.md) | Kotlin 2, Spring Boot 4, JVM 21 | 24/12/2026 |
| [003](ADR-003-postgresql-pgvector.md) | PostgreSQL 16 + pgvector | 28/11/2026 |
| [004](ADR-004-ios-web-clients.md) | SwiftUI cho iOS và Next.js cho web, phát triển song song | 24/12/2026 |
| [005](ADR-005-ai-gateway-model-router.md) | AI Gateway + Model Router | 28/11/2026 |
| [006](ADR-006-domain-events-outbox.md) | Domain event + transactional outbox | 28/11/2026 |
| [007](ADR-007-python-speech-service.md) | Python Speech Service từ Phase 3 | 28/11/2026 |
| [008](ADR-008-fsrs-kotlin-swift.md) | FSRS bằng Kotlin, port sang Swift, chung test vector | 24/12/2026 |
| [009](ADR-009-shared-topic-context.md) | Topic Context dùng chung | 28/11/2026 |
| [010](ADR-010-clean-architecture.md) | Clean Architecture trong từng module | 20/12/2026 |
| [011](ADR-011-contract-first-openapi.md) | OpenAPI code-first (SpringDoc 3.x + Orval) | 30/12/2026 |
| [012](ADR-012-monorepo-docs.md) | Monorepo là nguồn sự thật của tài liệu | 24/12/2026 |
| [013](ADR-013-architecture-tests.md) | Spring Modulith + Konsist + ArchUnit | 30/12/2026 |
| [014](ADR-014-data-access.md) | jOOQ + Spring Data JDBC, không JPA | 20/12/2026 |

Khi đổi quyết định, cập nhật ADR và bảng này qua PR được người phụ trách duyệt. AI agent không tự sửa thư mục này (xem [AGENTS.md](../../AGENTS.md) §9).
