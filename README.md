# English Unlocked – AI Language Coach

Monorepo chứa backend (Kotlin + Spring Boot 4), web (Next.js) và iOS (SwiftUI).

## Yêu cầu môi trường
- `mise` (`mise install`) quản lý JDK 21 (Temurin), Node 22, pnpm 10, Gradle 8.14, ktlint 1.5.0, `shellcheck 0.12.0` và `jq 1.8.2` theo [mise.toml](mise.toml) (trên macOS nên dùng bản chính thức từ `mise.run` để tránh lỗi TLS 1.3 của Homebrew `mise` khi xác thực Sigstore cho `jq`)
- Xcode (cho iOS)

## Lệnh nhanh (`Makefile`)
Chạy `make help` ở root để xem toàn bộ lệnh thống nhất qua `mise exec --`:
```bash
make gen          # Tái sinh OpenAPI spec (SpringDoc 3.x), Orval web client, design tokens và iOS String Catalog
make gen-openapi  # Xuất api/API_SPEC.yaml từ SpringDoc 3.x (không cần DB)
make gen-web      # Sinh TypeScript models + TanStack Query hooks vào apps/web/src/api/generated
make shell-lint   # Kiểm tra toàn bộ script shell (*.sh) bằng ShellCheck
make verify       # Chạy tests/ci, .claude/hooks, tests/evaluation, shell-lint, backend build và web lint/test/build
make ios-ci       # Build, test simulator và kiểm tra Release iOS
```

## Tài liệu OpenAPI (Swagger UI)
- Local/Dev: bật backend với profile `local` hoặc `dev` rồi mở `/swagger-ui.html` (tắt mặc định và ở `prod`).
- GitHub Pages (chỉ đọc): workflow [OpenAPI Docs (GitHub Pages)](.github/workflows/openapi-pages.yml) triển khai `api/docs/index.html` (Swagger UI 5.36.0 có SRI hash) cùng `api/API_SPEC.yaml` mỗi khi spec thay đổi trên `main`. Lần đầu cần bật **Settings → Pages → Source: GitHub Actions** trên repository GitHub.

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

## Cấu hình Live Evaluation cho Personality

Chạy từ gốc repo trong cùng một terminal Bash hoặc Zsh. Nếu chỉ cần kiểm thử
ngoại tuyến, chạy `AI_EVAL_LIVE=0 mise exec -- ./gradlew aiEval --agent=personality --suite=full`.
Chế độ này dùng phản hồi mẫu và không cần bốn biến dưới đây.

### 1. Chuẩn bị PostgreSQL và API key

Với máy local, làm theo [hướng dẫn hạ tầng](infra/README.md) để khởi động
PostgreSQL và chạy backend với profile local cho Flyway áp dụng migration.
Nếu dùng DB có sẵn, thay URL và tên tài khoản mẫu bằng thông tin của môi trường đánh giá.

| Biến | Giá trị cần dùng |
|---|---|
| `AI_EVAL_JDBC_URL` | URL JDBC của PostgreSQL, ví dụ `jdbc:postgresql://127.0.0.1:5432/english`. Không nhúng mật khẩu vào URL. |
| `AI_EVAL_DB_USER` | Tài khoản PostgreSQL có quyền đọc `ai.ai_model_config`, `ai.budget` và `ai.ai_usage_log`. Compose local dùng `english`. |
| `AI_EVAL_DB_PASSWORD` | Mật khẩu của tài khoản trên. Với Compose local, dùng `POSTGRES_PASSWORD` đã đặt khi khởi tạo volume. |
| `AI_OPENAI_API_KEY` | Khóa API của dự án OpenAI được phép gọi model đã cấu hình. Có thể tạo tại [API keys](https://platform.openai.com/api-keys). |

Kiểm tra trong PostgreSQL bằng truy vấn chỉ đọc sau.

```sql
SELECT task, provider, model, enabled FROM ai.ai_model_config WHERE task = 'CHAT_FAST';
```

Cần một dòng đang bật với provider `openai`, model khả dụng và đơn giá trong
`params` theo [hướng dẫn AI Gateway](backend/modules/ai-gateway/README.md).
Nếu kết quả trống, cần cấu hình task trước khi chạy live.

### 2. Đặt biến cho phiên terminal

Ví dụ sau dùng cấu hình Compose local. Nhập mật khẩu và API key khi terminal
hỏi. Ký tự nhập sẽ được ẩn. Không ghi khóa vào README, lịch sử lệnh hoặc Git.

```bash
{
  unset AI_EVAL_FIXTURE_ENDPOINT AI_EVAL_ROOT
  export AI_EVAL_JDBC_URL="jdbc:postgresql://127.0.0.1:${POSTGRES_PORT:-5432}/english"
  export AI_EVAL_DB_USER=english
  printf 'Mật khẩu PostgreSQL > '
  IFS= read -rs AI_EVAL_DB_PASSWORD
  printf '\nOpenAI API key > '
  IFS= read -rs AI_OPENAI_API_KEY
  printf '\n'
  export AI_EVAL_DB_PASSWORD AI_OPENAI_API_KEY
}
```

Kiểm tra các biến trong môi trường chạy mà không in giá trị. Nếu thiếu biến,
đặt lại trong chính terminal này. Lệnh kiểm tra chỉ xác nhận biến có nội dung.

```bash
mise exec -- python3 - <<'PY'
import os
names = ("AI_EVAL_JDBC_URL", "AI_EVAL_DB_USER", "AI_EVAL_DB_PASSWORD", "AI_OPENAI_API_KEY")
missing = [name for name in names if not os.getenv(name, "").strip()]
if missing:
    raise SystemExit("Thiếu " + ", ".join(missing))
print("Đã đặt đủ 4 biến.")
PY
```

### 3. Chạy đánh giá và dọn biến

**Live có thể phát sinh phí.** Lệnh dưới đây chạy 12 ca. Đổi `full` thành
`smoke` để chỉ chạy 10 ca đầu. Kiểm tra báo cáo có `provider=live`.
Prompt v1 vẫn là `DRAFT`. Xem [cách đọc kết quả Safety](evaluation/README.md).

```bash
AI_EVAL_LIVE=1 mise exec -- ./gradlew aiEval --agent=personality --suite=full
```

Sau khi chạy xong, xóa các biến khỏi phiên terminal.

```bash
unset AI_OPENAI_API_KEY AI_EVAL_JDBC_URL AI_EVAL_DB_USER AI_EVAL_DB_PASSWORD
```

## CI backend

Hai workflow chạy trên mọi pull request và khi merge lên `main`. Commit mới trên cùng PR hủy lần chạy cũ; mỗi lượt chạy trên `main` có group riêng nên không bị hủy.

[Backend CI](.github/workflows/ci.yml), job `verify` (tối đa 10 phút):
1. Cài `shellcheck 0.12.0` và `jq 1.8.2` khớp [mise.toml](mise.toml) (xác thực `sha256sum`), kiểm tra cấu hình CI trong `tests/ci`, và chạy [`shell-lint.sh`](.github/scripts/shell-lint.sh) (fail-fast trước `./gradlew build`).
2. `./gradlew build`: compile, unit test, Testcontainers (PostgreSQL thật, toàn bộ Flyway migration), ArchUnit/Konsist (L1–L3, C1–C4, R1–R5), ktlint, detekt. Report test được upload kể cả khi fail, giữ 7 ngày.
3. Buildpacks tạo image `english-unlocked/app:<head SHA của PR>` trên runner, không push.
4. [`smoke-test.sh`](.github/scripts/smoke-test.sh) chạy image với profile `prod` cạnh `pgvector/pgvector:pg16`, yêu cầu health và `db` UP trong `SMOKE_HEALTH_TIMEOUT` giây (mặc định 120, mỗi request tối đa 5 giây, in log app khi fail), rồi kiểm tra `flyway_schema_history` có ít nhất một migration thành công và không có migration lỗi.

Gradle được cache bằng `gradle/actions/setup-gradle` với `cache-provider: basic` (mã nguồn mở), cùng `org.gradle.caching` và `org.gradle.parallel` trong `gradle.properties`.

Khi EUALC-32 bổ sung module `:modules:srs`, Gradle sẽ dùng `tests/fsrs/vectors.json` làm input cho riêng `:modules:srs:test`. Thay đổi vector sẽ làm đổi khóa cache của task này. Các test khác vẫn dùng cache như cũ. Task `aiEval` hiện chạy mỗi lần gọi vì là task `Exec` không khai báo output.

Chạy `mise exec -- python3 -m unittest discover -s tests/evaluation -p test_gradle_cache.py -v` để kiểm tra cả ba hành vi bằng project Gradle tạm, vector giả lập và runner cục bộ.

[API compatibility](.github/workflows/api-compat.yml), job `openapi-breaking`:
- Trên PR, so `api/API_SPEC.yaml` của merge commit với `HEAD^1` (main tại thời điểm merge), checkout sâu 2 commit. Khi push `main`, checkout đủ lịch sử, so với `github.event.before` và chỉ báo cáo. Commit bị force-push đè sẽ làm check đỏ; ruleset cần chặn force-push.
- oasdiff 1.46.0 với `--fail-on ERR` và [`severity-levels.txt`](.github/oasdiff/severity-levels.txt), nâng việc xóa field response optional, xóa field request và xóa parameter lên mức lỗi. Bước self-test chạy oasdiff thật trên `tests/ci/oasdiff` trước khi kiểm tra spec.
- Breaking change có chủ đích: gắn label `breaking-change-approved`. Workflow chạy lại, vẫn in diff nhưng không fail. Label không bỏ qua lỗi công cụ (spec sai cú pháp, không đọc được base).
- Diff đầy đủ nằm trong job summary.

Mã thoát của [`openapi-compat.sh`](.github/scripts/openapi-compat.sh): `0` tương thích hoặc chỉ báo cáo, `1` breaking change, `2` lỗi công cụ hoặc đầu vào.

Chạy cục bộ với Docker đang hoạt động, Python 3, Ruby (đọc YAML bằng thư viện chuẩn), `shellcheck` và `jq` (qua `mise install`).

```bash
python3 -m unittest discover -s tests/ci -v
mise exec -- ./gradlew build
mise exec -- ./gradlew :app:bootBuildImage --imageName=english-unlocked/app:local
.github/scripts/smoke-test.sh english-unlocked/app:local
OASDIFF=/path/to/oasdiff .github/scripts/oasdiff-selftest.sh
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

Để bắt buộc CI đạt trước khi merge, chọn `verify` và `openapi-breaking` làm required status check trong ruleset của nhánh `main`.

## Chạy Web (`apps/web`)
```bash
make web-install
make gen-web
make web-dev
```

## Chạy iOS (`apps/ios`)
Mở `apps/ios` bằng Xcode, thêm 3 Swift packages (`swift-openapi-generator`, `swift-openapi-runtime`, `swift-openapi-urlsession`), bật build tool plugin `OpenAPIGenerator` cho target `EnglishUnlocked`, rồi Run trên iOS Simulator.
