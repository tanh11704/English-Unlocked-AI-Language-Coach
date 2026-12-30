#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
POSTGRES_PASSWORD="$(openssl rand -hex 24)"
REDIS_PASSWORD="$(openssl rand -hex 24)"
MINIO_ROOT_PASSWORD="$(openssl rand -hex 24)"
export POSTGRES_PASSWORD REDIS_PASSWORD MINIO_ROOT_PASSWORD
export MINIO_ROOT_USER="test-user"
export POSTGRES_PORT=0 REDIS_PORT=0 MINIO_PORT=0 MINIO_CONSOLE_PORT=0
compose() {
  docker compose --env-file /dev/null -p "eualc-test-$$" -f infra/docker-compose.yml "$@"
}
compose config --quiet
trap 'compose down -v' EXIT
compose up --wait --wait-timeout 120
test "$(compose exec -T postgres psql -U english -d english -Atc "SELECT current_setting('server_version_num')::int / 10000, extname FROM pg_extension WHERE extname='vector'")" = '16|vector'
test "$(compose exec -T redis redis-cli ping)" = 'PONG'
port=$(compose port minio 9000)
curl -fsS "http://$port/minio/health/live"
echo 'Postgres 16 + vector, Redis and MinIO passed'
