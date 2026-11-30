# Runbook de despliegue

Imputeitor usa `application.yml` por defecto y `docker/.env` como única configuración.

## 1. Requisitos

- Docker y Docker Compose.
- `docker/.env` completo: base de datos, `JWT_SECRET`, SMTP y `FRONTEND_URL`.
- Maildev si se usa la activación local (`http://localhost:1080`).

## 2. Arranque

```bash
docker compose -f docker/docker-compose.yml up -d --build
```

Maildev arranca con el stack.

Comprobar salud:

```bash
curl -fsS http://localhost:8080/actuator/health
curl -s -o /dev/null -w "%{http_code}\n" http://localhost:3000/
curl -s -o /dev/null -w "%{http_code}\n" http://localhost:1080/
```

El frontend y Maildev pueden aparecer como `unhealthy` en Docker por sus healthchecks internos de `localhost`; la
comprobación válida es la respuesta HTTP desde el host.

## 3. Activación del administrador

La migración `V7` inutiliza la contraseña histórica del administrador si sigue en primer acceso.

1. Abrir `FRONTEND_URL` (por defecto `http://localhost:3000`).
2. Pulsar **"Primer acceso / Activar cuenta"**.
3. Introducir `000001`.
4. Recoger el enlace en Maildev o en el buzón configurado.
5. Definir la contraseña y entrar.

Para cambiar el email del administrador en la base:

```bash
docker compose -f docker/docker-compose.yml exec -T postgres \
  sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB"' <<'SQL'
UPDATE users SET email = 'admin@tu-dominio.example' WHERE employee_number = '000001';
SQL
```

Si el correo no está disponible, se puede usar temporalmente `ACTIVATION_LOG_TOKEN=true` en `docker/.env` y leer el
token de los logs del backend.

## 4. Smoke

```bash
API_URL=http://localhost:8080 \
FRONTEND_URL=http://localhost:3000 \
SMOKE_EMPLOYEE=000001 \
SMOKE_PASSWORD='<contraseña>' \
SMOKE_ADMIN_EMPLOYEE=000001 \
SMOKE_ADMIN_PASSWORD='<contraseña>' \
node scripts/smoke.mjs
```

El smoke es de solo lectura: health, frontend, login, `/me`, 401/403 y exportación XLSX/PDF.

## 5. Backup

```bash
./scripts/backup.sh
```

El backup se guarda en `backups/` con formato `pg_dump -Fc` y permisos restringidos.

## 6. Restauración y rollback

```bash
./scripts/restore.sh backups/imputar-AAAAMMDDTHHMMSSZ.dump --yes
./scripts/rollback.sh backups/imputar-AAAAMMDDTHHMMSSZ.dump --yes
```

`rollback.sh` detiene backend y frontend, restaura el backup, vuelve a arrancar y ejecuta el smoke si
`SMOKE_EMPLOYEE` y `SMOKE_PASSWORD` están configurados.

## 7. Datos de prueba

El servicio `seed` del compose ejecuta `docker/seed.sql` después de que el backend esté sano. También se puede
lanzar a mano:

```bash
./scripts/seed-data.sh
```

Crea 10 empleados (`000002`–`000011`), con contraseña inicial igual al número de empleado, `first_login=true` y emails
`@example.com`. Cambia los emails del SQL para datos reales.

## 8. Logs y estado

```bash
docker compose -f docker/docker-compose.yml ps
docker compose -f docker/docker-compose.yml logs -f backend
```

## 9. Referencias

- `.agents/release-readiness.md`: checklist de release y evidencia.
- `.agents/test-plan.md`: alcance, escenarios y criterios de salida.
- `.agents/exploratory-charters.md`: sesiones exploratorias.
