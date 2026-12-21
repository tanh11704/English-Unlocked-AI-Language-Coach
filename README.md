# English Unlocked – AI Language Coach

Monorepo chứa backend (Kotlin + Spring Boot 4), web (Next.js) và iOS (SwiftUI).

## Yêu cầu môi trường
- JDK 21 (Temurin)
- Node.js LTS + pnpm
- Xcode (cho iOS)

## Chạy Backend
Xem [hướng dẫn Docker Compose và Spring profiles](infra/README.md) để chạy PostgreSQL, Redis và MinIO local.

```bash
./gradlew build
./gradlew :app:bootRun
```
Kiểm tra lint:
```bash
./gradlew ktlintFormat detekt
```

## Chạy Web (`apps/web`)
```bash
cd apps/web
pnpm install
pnpm gen:api
pnpm dev
```

## Chạy iOS (`apps/ios`)
Mở `apps/ios` bằng Xcode, thêm 3 Swift packages (`swift-openapi-generator`, `swift-openapi-runtime`, `swift-openapi-urlsession`), bật build tool plugin `OpenAPIGenerator` cho target `EnglishUnlocked`, rồi Run trên iOS Simulator.
