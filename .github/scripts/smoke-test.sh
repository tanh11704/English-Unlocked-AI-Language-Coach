#!/usr/bin/env bash
# Smoke test for the backend image: start it with the prod profile against a real PostgreSQL,
# require health and db UP, then require a clean Flyway history.
# Usage: smoke-test.sh <image>
# With SMOKE_TEST_LIB=1 the file only defines the checks below (used by tests/ci).
set -euo pipefail

# Health body must report overall UP and the db component UP.
assert_health_up() {
  jq -e '.status == "UP" and .components.db.status == "UP"' <<<"$1" >/dev/null 2>&1
}

# At least one successful migration and no failed one.
assert_flyway_history() {
  local success=$1 failed=$2
  [[ "$success" =~ ^[0-9]+$ && "$failed" =~ ^[0-9]+$ ]] && ((success >= 1 && failed == 0))
}

# Poll the health endpoint until status and db are UP or the deadline passes.
# Each request is capped by --max-time so a hung app cannot stall the job.
# Usage: wait_for_health <url> <timeout-seconds> [container]. Returns 1 on timeout or if the container stops.
wait_for_health() {
  local url=$1 timeout=$2 container=${3:-} body=""
  local deadline=$((SECONDS + timeout))
  while ((SECONDS < deadline)); do
    if [[ -n "$container" && "$(docker inspect -f '{{.State.Running}}' "$container" 2>/dev/null)" != true ]]; then
      echo "Application container stopped before becoming healthy" >&2
      return 1
    fi
    body="$(curl -s --max-time 5 "$url" || true)"
    if assert_health_up "$body"; then
      echo "Health: $(jq -c '{status, db: .components.db.status}' <<<"$body")"
      return 0
    fi
    sleep 1
  done
  echo "Health check did not report status and db UP within ${timeout}s: ${body:-<no response>}" >&2
  return 1
}

if [[ "${SMOKE_TEST_LIB:-}" == 1 ]]; then
  if (return 0 2>/dev/null); then
    return 0
  fi
  exit 0
fi

image=${1:?usage: smoke-test.sh <image>}
health_timeout=${SMOKE_HEALTH_TIMEOUT:-120}
id="smoke-$$-$RANDOM"
network=$id db="$id-db" app="$id-app"

db_password="$(openssl rand -hex 24)"
# Redis and MinIO are not used yet; their placeholders still need values to start the app.
unused_password="$(openssl rand -hex 16)"
# Auth secrets (EUALC-24): random per run, 256 bit each, never echoed.
# prod requires SPRING_MAIL_HOST; the smoke test sends no mail, so an unresolvable host is enough.
auth_jwt_secret="$(openssl rand -hex 32)"
auth_code_hmac_key="$(openssl rand -hex 32)"
if [[ -n "${GITHUB_ACTIONS:-}" ]]; then
  echo "::add-mask::$db_password"
  echo "::add-mask::$unused_password"
  echo "::add-mask::$auth_jwt_secret"
  echo "::add-mask::$auth_code_hmac_key"
fi

cleanup() {
  local status=$?
  if ((status != 0)) && docker inspect "$app" >/dev/null 2>&1; then
    echo "--- last application log lines ---"
    docker logs --tail 80 "$app" 2>&1 || true
  fi
  docker rm -f "$app" "$db" >/dev/null 2>&1 || true
  docker network rm "$network" >/dev/null 2>&1 || true
  exit "$status"
}
trap cleanup EXIT

docker network create "$network" >/dev/null
docker run -d --name "$db" --network "$network" \
  -e POSTGRES_USER=english -e POSTGRES_DB=english -e POSTGRES_PASSWORD="$db_password" \
  pgvector/pgvector:pg16 >/dev/null

# The entrypoint first runs a socket-only init server, so wait for TCP.
for _ in $(seq 1 60); do
  docker exec "$db" pg_isready -h 127.0.0.1 -U english -d english >/dev/null 2>&1 && break
  sleep 1
done
docker exec "$db" pg_isready -h 127.0.0.1 -U english -d english >/dev/null

docker run -d --name "$app" --network "$network" -p 127.0.0.1::8080 \
  -e SPRING_PROFILES_ACTIVE=prod \
  -e POSTGRES_HOST="$db" -e POSTGRES_PASSWORD="$db_password" \
  -e REDIS_HOST=redis.invalid -e REDIS_PASSWORD="$unused_password" \
  -e MINIO_ENDPOINT=http://minio.invalid -e MINIO_ROOT_USER=smoke -e MINIO_ROOT_PASSWORD="$unused_password" \
  -e MANAGEMENT_ENDPOINT_HEALTH_SHOW_COMPONENTS=always \
  -e AUTH_JWT_SECRET="$auth_jwt_secret" -e AUTH_CODE_HMAC_KEY="$auth_code_hmac_key" \
  -e SPRING_MAIL_HOST=smtp.invalid \
  "$image" >/dev/null
port="$(docker port "$app" 8080/tcp | head -n1 | sed 's/.*://')"

wait_for_health "http://127.0.0.1:$port/actuator/health" "$health_timeout" "$app"

read -r success failed < <(docker exec "$db" psql -U english -d english -tA -F ' ' -c \
  "select count(*) filter (where success), count(*) filter (where not success) from flyway_schema_history")
if ! assert_flyway_history "$success" "$failed"; then
  echo "Flyway history is not clean: success=$success failed=$failed" >&2
  exit 1
fi
echo "Flyway: $success successful migration(s), $failed failed"
echo "Smoke test passed for $image"
