#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
COMPOSE_FILE="$ROOT_DIR/docker/docker-compose.yml"
ENV_FILE="${ENV_FILE:-$ROOT_DIR/docker/.env}"

if [[ ! -f "$ENV_FILE" ]]; then
  echo "ERROR: no existe $ENV_FILE" >&2
  exit 1
fi

docker compose -f "$COMPOSE_FILE" --env-file "$ENV_FILE" exec -T postgres \
  sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -v ON_ERROR_STOP=1' \
  < "$ROOT_DIR/docker/seed.sql"

echo "Seed completado."
echo "Usuarios: 000002 a 000011."
echo "Datos: proyectos, configuración, jerarquía, imputaciones, auditoría y tokens de ejemplo."
echo "Contraseña inicial de los empleados: el propio número de empleado."
echo "Estado: first_login=true; activar desde 'Primer acceso / Activar cuenta'."
