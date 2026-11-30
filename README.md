# Imputeitor

Aplicación web para imputar horas a proyectos por cuenta de empleado, con número de empleado de 6 dígitos, activación
por email, aprobación de horas por línea, jerarquía organizativa, auditoría configurable y exportación de informes
XLSX/PDF. El director de la Unidad opera con el rol `ADMIN`.

## Stack

- Backend: Java 25, Spring Boot 4.2, Gradle 9.9 (Groovy DSL), PostgreSQL 18, Flyway, JWT
- Frontend: React 19 + TypeScript (Vite), SPA servida por Nginx
- Infra: Docker Compose (on-premise)

## Estructura

- `backend/`: API REST, dominio DDD, seguridad JWT, migraciones Flyway
- `frontend/`: SPA React para login, activación, imputación, aprobaciones, administración y exportación
- `docker/`: `docker-compose.yml` y configuración de Nginx
- `postman/`: colección y variables de Postman

El build es un único módulo Gradle en la raíz; no existe `backend/build.gradle`.

## Funcionalidades

### Identidad y acceso

- Login por número de empleado (exactamente 6 dígitos) y contraseña con JWT.
- Primer acceso bloqueado hasta activar la cuenta: el login devuelve `activationRequired=true`,
  envía un email con token y no emite JWT. El empleado define su contraseña en
  `/?view=activate&token=...`.
- Acceso público **"Primer acceso / Activar cuenta"** en el login: solicita el enlace de
  activación con el número de empleado, sin autenticarse, al email configurado.
- La SPA no usa router: resuelve los enlaces por query string (`?view=activate&token=...`,
  `?view=reset&token=...`) y el acceso público con `?view=activate-request`.
- El email es obligatorio en el alta y solo el administrador puede cambiarlo. Al corregirlo para un
  usuario pendiente se invalida el enlace anterior y se reenvía la activación al nuevo correo.
- Recuperación de contraseña por email (`/?view=reset&token=...`) y cambio de contraseña
  autenticado.
- Logout con registro de auditoría (el JWT es stateless y no se revoca en servidor).
- Alta y edición de usuarios por administración, activación/desactivación, reseteo de contraseña
  e importación CSV.

### Imputación y aprobación

- Imputación multilínea por proyecto y fecha, con expansión de rangos y salto de fines de semana.
- Reglas bloqueantes: horas mayores que cero, máximo diario configurable, fecha no futura,
  proyecto activo y sin duplicados por empleado, proyecto y fecha.
- Advertencia semanal cuando no se alcanza el objetivo, usando el override del proyecto si existe.
- Estado por línea: `PENDING`, `APPROVED`, `REJECTED` y `CLOSED`.
- El empleado puede editar o eliminar sus horas mientras estén `PENDING` o `REJECTED`; al editar
  una rechazada vuelve a `PENDING`.
- Solo administración puede modificar o cuadrar horas `APPROVED` o `CLOSED`, siempre con motivo y
  auditoría.
- Aprobación y rechazo en bloque por empleado y periodo; el rechazo exige motivo. Cierre manual de
  líneas aprobadas.

### Administración y reporting

- Director = `ADMIN`: consulta las horas del equipo, aprueba, cuadra y exporta.
- Usuarios, proyectos, jerarquía, auditoría y configuración de horas: solo `ADMIN`.
- Exportación XLSX/PDF por secciones con estado y motivo de rechazo.
- Importación CSV de usuarios y proyectos.
- Auditoría asíncrona configurable de login, activación, cambios de horas, aprobaciones,
  exportaciones y administración.

## Desarrollo local

Requisitos: Java 25, Node 22+, Docker.

1. Levantar PostgreSQL y Maildev. Compose lee automáticamente `docker/.env`:

```bash
docker compose -f docker/docker-compose.yml up -d postgres maildev
```

2. Backend:

```bash
export JWT_SECRET="cambia-este-secreto-en-produccion-minimo-256-bits"
export DB_URL="jdbc:postgresql://localhost:5432/imputar?currentSchema=public"
export DB_USERNAME=imputar
export DB_PASSWORD=imputar_password
export SMTP_HOST=localhost
export SMTP_PORT=1025
export FRONTEND_URL=http://localhost:5173
./gradlew bootRun
```

3. Frontend:

```bash
cd frontend
npm ci
npm run dev
```

Vite sirve en `http://localhost:5173` y proxya `/api` al backend en `http://localhost:8080`.

### Stack completo con Docker

```bash
docker compose -f docker/docker-compose.yml up -d --build
```

- Frontend: `http://localhost:3000`
- Backend: `http://localhost:8080`
- Maildev: `http://localhost:1080`

El servicio `seed` se ejecuta después de que el backend esté sano y crea los 10 empleados de prueba de forma
idempotente; termina solo.

El compose usa PostgreSQL 18 con el volumen `postgres_data_v18` montado en `/var/lib/postgresql`.
Un volumen creado con PostgreSQL 16 no se puede reutilizar tal cual: hay que migrarlo con
`pg_upgrade` o descartarlo (en desarrollo, `docker compose -f docker/docker-compose.yml down -v`).

### Credenciales iniciales

- Empleado: `000001`
- Email: `admin@imputar.com`. En local, Maildev recibe el enlace; para un despliegue real, usa un buzón real.
- La migración `V7` inutiliza la contraseña histórica si la cuenta sigue en primer acceso. No se
  publica ninguna contraseña por defecto.
- La activación se solicita desde el botón **"Primer acceso / Activar cuenta"**. El enlace llega al
  email configurado y permite definir la contraseña.
- Si el SMTP no entrega, el enlace se puede obtener temporalmente de los logs con
  `ACTIVATION_LOG_TOKEN=true`; vuelve a ponerlo en `false` después.
- El email es obligatorio y solo el administrador puede corregirlo. Al cambiarlo para un usuario
  pendiente se invalida el enlace anterior y se reenvía la activación al nuevo correo.

## Migraciones

Flyway se ejecuta al arrancar (autoconfiguración de Spring Boot). No se editan migraciones ya
aplicadas: cualquier cambio va en una migración nueva.

- `V1`: esquema inicial y seed del administrador.
- `V2`: presencia de usuarios (`last_seen_at`).
- `V3`: unicidad por empleado, proyecto y fecha.
- `V4`: normaliza `ADMIN001` a `000001` y exige `^[0-9]{6}$`. Antes de desplegar sobre una base con
  datos:
  ```sql
  SELECT employee_number FROM users WHERE employee_number !~ '^[0-9]{6}$';
  ```
  Si devuelve filas, corregirlas antes de arrancar; de lo contrario la migración aborta.
- `V5`: tokens de activación de cuenta.
- `V6`: estados de aprobación por línea. Las imputaciones históricas pasan a `APPROVED` con
  `reviewed_at = updated_at` y sin revisor.
- `V7`: rota el hash del administrador si sigue en primer acceso para inutilizar la contraseña
  histórica. La activación se hace desde el botón público.

## Datos de prueba

`docker/seed.sql` es idempotente y rellena las tablas de dominio: usuarios, proyectos, configuración semanal,
configuración de auditoría, jerarquía e historial, imputaciones en todos los estados, eventos de auditoría y tokens
de ejemplo usados/expirados. El servicio `seed` del compose lo ejecuta automáticamente después de las migraciones;
también se puede lanzar a mano:

```bash
./scripts/seed-data.sh
```

- Empleados: `000002` a `000011`, rol `USER`, activos y en primer acceso.
- Proyectos: `PRJ-001` a `PRJ-005`, con uno inactivo.
- Imputaciones en `PENDING`, `APPROVED`, `REJECTED` y `CLOSED`, repartidas por empleado y proyecto.
- Jerarquía con enlaces e historial, configuración semanal y configuración de auditoría.
- Eventos de auditoría de ejemplo y tokens usados/expirados para no permitir autenticación.
- Contraseña inicial de los empleados: el propio número de empleado.
- La activación se hace desde **"Primer acceso / Activar cuenta"**; con Maildev el enlace llega a
  `http://localhost:1080`.
- Ejecutarlo dos veces no duplica datos.
- Para datos reales, cambia los emails del SQL o usa datos reales antes de ejecutarlo. El fichero SQL está en
  `docker/seed.sql`.
- Usa las variables de `docker/.env` del compose.

## Configuración

Una sola configuración: Spring Boot usa `application.yml` por defecto y `docker/.env` para la aplicación.

## Variables de entorno

Base en `docker/.env`:

- `DB_NAME`, `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `DB_URL_DOCKER`, `POSTGRES_PORT`
- `JWT_SECRET` (mínimo 32 caracteres), `JWT_EXPIRATION`
- `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD`, `SMTP_AUTH`, `SMTP_TLS`, `SMTP_FROM`
- `SMTP_RESTRICT_DOMAIN`, `SMTP_CORPORATE_DOMAIN`
- `RESET_TOKEN_HOURS`, `ACTIVATION_TOKEN_HOURS`, `ACTIVATION_LOG_TOKEN`
- `FRONTEND_URL`, `BACKEND_PORT`, `FRONTEND_PORT`, `VITE_API_BASE_URL`, `TZ`

Variables de Compose que deben estar en `docker/.env`: `CONTAINER_PREFIX`,
`MAILDEV_SMTP_PORT` y `MAILDEV_HTTP_PORT`.

## Tests

```bash
./gradlew test                    # unitarios (excluye integración)
./gradlew integrationTest         # integración con Testcontainers (requiere Docker)
./gradlew check                   # unitarios + gate de cobertura 98 % líneas / 89 % ramas
./gradlew jacocoTestReport        # informe HTML/XML
```

Frontend:

```bash
cd frontend
npm ci
npm test
npm run lint
npm run build
```

E2E con Playwright sobre un stack Docker aislado, sin tocar el stack principal:

```bash
cd frontend
npm run e2e:install
bash ../scripts/e2e-stack.sh
```

El script usa el proyecto `imputeitor-e2e`, puertos propios y un volumen limpio; al terminar hace
`down -v` salvo que se pase `--keep`. Los flujos cubiertos son activación por email, solicitud pública,
alta y aprobación de horas, exportación XLSX/PDF y matriz de acceso empleado/admin.

## Cobertura

- `./gradlew check` aplica el gate de 98 % de líneas y 89 % de ramas, además de las reglas por paquete.
- `./gradlew integrationTest jacocoTestReport` fusiona unitarios e integración.
- `./gradlew coverageRatchet` falla si la cobertura baja; `coverageRatchetUpdate` actualiza el baseline (99,00 % de
  líneas y 90,75 % de ramas en la última revisión).
- Umbrales, exclusiones y siguiente paso (PIT): `docs/coverage.md`.

## QA

- `.agents/qa-project-context.md`: contexto de producto, stack, tests, CI y convenciones.
- `.agents/risk-matrix.md`: riesgos, heatmap y modos de fallo.
- `.agents/test-plan.md`: plan de pruebas.
- `.agents/release-readiness.md`: checklist go/no-go y evidencia.
- `.agents/exploratory-charters.md`: charters de exploración manual.
- `docs/runbook.md`: despliegue, smoke, backup y rollback.

## Endpoints

### Auth — `/api/auth`

| Método | Ruta                 | Acceso      |
|--------|----------------------|-------------|
| POST   | `/login`             | Público     |
| POST   | `/activate`          | Público     |
| POST   | `/activation/resend` | Público     |
| POST   | `/forgot-password`   | Público     |
| POST   | `/reset-password`    | Público     |
| POST   | `/change-password`   | Autenticado |
| POST   | `/logout`            | Autenticado |
| GET    | `/me`                | Autenticado |

`/activation/resend` es el endpoint público que usa el botón "Primer acceso / Activar cuenta". Solo
acepta `employeeNumber`; el enlace se envía al email configurado y no permite cambiarlo.

### Usuarios — `/api/users`

| Método | Ruta                   | Acceso      |
|--------|------------------------|-------------|
| GET    | `/`                    | ADMIN       |
| GET    | `/all`                 | ADMIN       |
| GET    | `/stats`               | Autenticado |
| POST   | `/`                    | ADMIN       |
| PUT    | `/{id}`                | ADMIN       |
| POST   | `/{id}/reset-password` | ADMIN       |
| POST   | `/bulk-import`         | ADMIN       |
| GET    | `/my-subordinates`     | Autenticado |
| GET    | `/has-subordinates`    | Autenticado |

### Jerarquía — `/api/hierarchy`

| Método | Ruta                     | Acceso                    |
|--------|--------------------------|---------------------------|
| GET    | `/`                      | ADMIN                     |
| GET    | `/subordinates/{userId}` | ADMIN o el propio usuario |
| GET    | `/superiors/{userId}`    | ADMIN o el propio usuario |
| POST   | `/links`                 | ADMIN                     |
| DELETE | `/links/{id}`            | ADMIN                     |

### Proyectos — `/api/projects`

| Método | Ruta           | Acceso      |
|--------|----------------|-------------|
| GET    | `/`            | Autenticado |
| GET    | `/all`         | ADMIN       |
| POST   | `/`            | ADMIN       |
| PUT    | `/{id}`        | ADMIN       |
| POST   | `/bulk-import` | ADMIN       |
| GET    | `/config`      | Autenticado |
| PUT    | `/config`      | ADMIN       |

### Imputaciones — `/api/time-entries`

| Método | Ruta             | Acceso                                                |
|--------|------------------|-------------------------------------------------------|
| POST   | `/`              | Autenticado                                           |
| GET    | `/my`            | Autenticado                                           |
| GET    | `/team`          | ADMIN                                                 |
| GET    | `/all`           | ADMIN                                                 |
| PUT    | `/{id}`          | Propietario en `PENDING`/`REJECTED`; ADMIN con motivo |
| PATCH  | `/{id}/approval` | ADMIN                                                 |
| PATCH  | `/approval`      | ADMIN                                                 |
| DELETE | `/{id}`          | Propietario en `PENDING`/`REJECTED`; ADMIN con motivo |

### Auditoría — `/api/audit` (ADMIN)

| Método | Ruta      |
|--------|-----------|
| GET    | `/events` |
| GET    | `/config` |
| PUT    | `/config` |

### Reportes — `/api/reports` (ADMIN)

| Método | Ruta                                 |
|--------|--------------------------------------|
| POST   | `/export?from=&to=&format=xlsx\|pdf` |

### Salud

| Método | Ruta               | Acceso  |
|--------|--------------------|---------|
| GET    | `/actuator/health` | Público |

## Colección Postman

Importar `postman/Imputeitor.postman_collection.json` y
`postman/Imputeitor.postman_environment.json`. Ajustar `baseUrl`, `adminEmployeeNumber` y
`adminPassword` en la colección. El script del login guarda el token en la variable de colección
`token`.
