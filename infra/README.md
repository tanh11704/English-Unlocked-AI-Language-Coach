# Hạ tầng local

Từ gốc repo, dùng Docker Compose v2 có hỗ trợ --wait hoặc mới hơn. Chạy các lệnh sau một lần trong cùng terminal. Giữ nguyên mật khẩu PostgreSQL khi dùng lại volume cũ. Có thể lưu các giá trị vào trình quản lý secrets cá nhân để nạp lại cho phiên sau. Không commit .env.

```sh
POSTGRES_PASSWORD="$(openssl rand -hex 24)"
REDIS_PASSWORD="$(openssl rand -hex 24)"
MINIO_ROOT_PASSWORD="$(openssl rand -hex 24)"
export POSTGRES_PASSWORD REDIS_PASSWORD MINIO_ROOT_PASSWORD
export MINIO_ROOT_USER=englishlocal
docker compose -f infra/docker-compose.yml up -d --wait
docker compose -f infra/docker-compose.yml ps
SPRING_PROFILES_ACTIVE=local mise exec -- ./gradlew :app:bootRun
```

Các cổng chỉ lắng nghe trên 127.0.0.1. PostgreSQL 16 dùng database và user english, cổng POSTGRES_PORT mặc định 5432. Redis dùng REDIS_PORT 6379. MinIO có API tại MINIO_PORT 9000 và console tại http://127.0.0.1:9001 (MINIO_CONSOLE_PORT). Nếu trùng cổng, export cổng mới trước khi chạy Compose và backend.

Dừng bằng `docker compose -f infra/docker-compose.yml down`. Dữ liệu vẫn còn trong named volumes. Script SQL chỉ kích hoạt vector khi khởi tạo database trống. Không dùng down -v cho dữ liệu cần giữ.

## Profiles

Chọn SPRING_PROFILES_ACTIVE là local, dev hoặc prod. Spring đọc cấu hình từ môi trường process. File .env của Compose không tự nạp vào JVM. Với dev/prod, cấp thêm POSTGRES_HOST, REDIS_HOST và MINIO_ENDPOINT từ môi trường triển khai. Có thể ghi đè POSTGRES_USER và POSTGRES_DB. Dùng thông tin truy cập riêng cho từng môi trường. Không dùng stack local cho production.

Ticket này cấu hình endpoint và credentials. Identity vẫn dùng repository trong bộ nhớ. Profile test xác minh Spring đọc cấu hình, chưa phải kết nối từ ứng dụng tới dịch vụ.

## Kiểm tra
```sh
tests/infra/test-compose.sh
mise exec -- ./gradlew :app:test --tests '*SpringProfileTest'
```

Script tạo project riêng với port ngẫu nhiên, kiểm tra vector, Redis PING và HTTP health của MinIO, sau đó dọn container và volume của project test.

MinIO local dùng image bitnamilegacy/minio:2025.7.23 vì registry chính thức từ chối tải trong lần kiểm thử. Đây là bản lưu trữ, chỉ dùng với dữ liệu giả trên máy cá nhân.
