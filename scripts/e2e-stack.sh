#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
COMPOSE_FILE="$ROOT_DIR/docker/docker-compose.yml"
KEEP=0

if [[ "${1:-}" == "--keep" ]]; then
  KEEP=1
fi

export COMPOSE_PROJECT_NAME="${COMPOSE_PROJECT_NAME:-imputeitor-e2e}"
export CONTAINER_PREFIX="${CONTAINER_PREFIX:-imputeitor-e2e}"
export POSTGRES_PORT="${POSTGRES_PORT:-55432}"
export BACKEND_PORT="${BACKEND_PORT:-18080}"
export FRONTEND_PORT="${FRONTEND_PORT:-13000}"
export MAILDEV_SMTP_PORT="${MAILDEV_SMTP_PORT:-11025}"
export MAILDEV_HTTP_PORT="${MAILDEV_HTTP_PORT:-11080}"
export DB_NAME="${DB_NAME:-imputar}"
export DB_USERNAME="${DB_USERNAME:-imputar}"
export DB_PASSWORD="${DB_PASSWORD:-e2e-db-password}"
export JWT_SECRET="${JWT_SECRET:-e2e-jwt-secret-at-least-32-characters-long}"
export SMTP_HOST="${SMTP_HOST:-maildev}"
export SMTP_PORT="${SMTP_PORT:-1025}"
export SMTP_AUTH="${SMTP_AUTH:-false}"
export SMTP_TLS="${SMTP_TLS:-false}"
export SMTP_FROM="${SMTP_FROM:-noreply@imputar.local}"
export FRONTEND_URL="${FRONTEND_URL:-http://localhost:${FRONTEND_PORT}}"
export ACTIVATION_LOG_TOKEN="${ACTIVATION_LOG_TOKEN:-false}"
export ACTIVATION_TOKEN_HOURS="${ACTIVATION_TOKEN_HOURS:-72}"
export RESET_TOKEN_HOURS="${RESET_TOKEN_HOURS:-24}"

compose() {
  docker compose -f "$COMPOSE_FILE" "$@"
}

if [[ "${1:-}" == "--down" ]]; then
  compose down -v --remove-orphans
  exit 0
fi

cleanup() {
  if [[ "$KEEP" -eq 0 ]]; then
    compose down -v --remove-orphans >/dev/null 2>&1 || true
  fi
}

trap cleanup EXIT

wait_for() {
  local url="$1"
  local label="$2"
  for _ in $(seq 1 90); do
    if curl -fsS "$url" >/dev/null 2>&1; then
      return 0
    fi
    sleep 2
  done
  echo "ERROR: $label no responde en $url" >&2
  compose logs --tail=80 >&2 || true
  return 1
}

compose up -d --build postgres maildev backend frontend seed
wait_for "http://localhost:${BACKEND_PORT}/actuator/health" "backend"
wait_for "http://localhost:${FRONTEND_PORT}/" "frontend"
wait_for "http://localhost:${MAILDEV_HTTP_PORT}/" "Maildev"

seed_container="$(compose ps -aq seed || true)"
if [[ -n "$seed_container" ]]; then
  seed_status="$(docker wait "$seed_container")"
  if [[ "$seed_status" != "0" ]]; then
    echo "ERROR: seed falló con código $seed_status" >&2
    compose logs seed >&2 || true
    exit 1
  fi
fi

cd "$ROOT_DIR/frontend"
E2E_BASE_URL="http://localhost:${FRONTEND_PORT}" \
E2E_API_URL="http://localhost:${BACKEND_PORT}" \
E2E_MAILDEV_URL="http://localhost:${MAILDEV_HTTP_PORT}" \
npm run e2e
