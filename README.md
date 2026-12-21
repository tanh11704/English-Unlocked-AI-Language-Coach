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

## CI backend

[Backend CI](.github/workflows/ci.yml) chạy trên pull request và khi push lên `main`.
Job `verify` dừng nếu build, unit test, Testcontainers, ArchUnit hoặc contract test thất bại.
`oasdiff breaking --fail-on ERR` so sánh `api/API_SPEC.yaml` với commit gốc của PR
hoặc commit trước lần push. Lần tạo `main` đầu tiên chưa có mốc để so sánh.
Sau khi kiểm tra đạt, Buildpacks tạo image trên runner, không đẩy lên registry.

Chạy cục bộ với Docker đang hoạt động, Python 3 và Ruby (đọc YAML bằng thư viện chuẩn).

```bash
python3 -m unittest discover -s tests/ci -v
mise exec -- ./gradlew build
mise exec -- ./gradlew :app:bootBuildImage
```

Nếu Gradle chỉ hiện `Building image` trong lần chạy đầu, hãy tải trước hai image
mặc định của Spring Boot 4.2.0 để xem tiến độ từng lớp trong terminal.
Chạy lần lượt các lệnh sau trong cùng Docker context khi không có build đang chạy.

```bash
docker pull paketobuildpacks/ubuntu-resolute-builder:latest
docker pull paketobuildpacks/ubuntu-resolute-run-tiny:latest
mise exec -- ./gradlew :app:bootBuildImage --pullPolicy=IF_NOT_PRESENT
```

`IF_NOT_PRESENT` dùng lại image đã tải. Chạy lại hai lệnh `docker pull` khi cần
cập nhật image. Buildpacks vẫn cần mạng để tải JRE nếu cache trống.

Để bắt buộc CI đạt trước khi merge, chọn `verify` làm required status check trong ruleset của nhánh đích.

## Chạy Web (`apps/web`)
```bash
cd apps/web
pnpm install
pnpm gen:api
pnpm dev
```

## Chạy iOS (`apps/ios`)
Mở `apps/ios` bằng Xcode, thêm 3 Swift packages (`swift-openapi-generator`, `swift-openapi-runtime`, `swift-openapi-urlsession`), bật build tool plugin `OpenAPIGenerator` cho target `EnglishUnlocked`, rồi Run trên iOS Simulator.
