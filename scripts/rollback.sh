#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
BACKUP_FILE="${1:-}"
CONFIRM="${2:-}"

if [[ -z "$BACKUP_FILE" || "$CONFIRM" != "--yes" ]]; then
  echo "Uso: $0 <backup.dump> --yes" >&2
  exit 1
fi

"$ROOT_DIR/scripts/restore.sh" "$BACKUP_FILE" --yes

if [[ -n "${SMOKE_EMPLOYEE:-}" && -n "${SMOKE_PASSWORD:-}" ]]; then
  node "$ROOT_DIR/scripts/smoke.mjs"
else
  echo "SMOKE_EMPLOYEE/SMOKE_PASSWORD no configurados; smoke omitido."
fi
