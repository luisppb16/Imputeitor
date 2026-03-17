# ProgramaPaImputar

Aplicacion web para imputar horas a proyectos con jerarquia multinivel, auditoria configurable y exportacion de reportes XLSX.

## Stack

- Backend: `Java 21`, `Spring Boot`, `Gradle (Groovy DSL)`, `PostgreSQL`, `JWT`
- Frontend: `React + TypeScript` (Vite)
- Infra: `Docker Compose` (on-premise)

## Estructura

- `backend/`: API REST, dominio DDD, seguridad JWT, migraciones Flyway
- `frontend/`: SPA React para login, imputacion, consulta y exportacion
- `docker-compose.yml`: stack completo (`postgres`, `maildev`, `backend`, `frontend`)

## Funcionalidades implementadas (MVP)

- Autenticacion por numero de empleado + contrasena con JWT
- Cambio de contrasena y reset por email (SMTP)
- Gestion de usuarios por admin + importacion masiva CSV
- Gestion de proyectos por admin + importacion masiva CSV
- Jerarquia multinivel (superiores/subordinados) editable por admin
- Imputacion de horas por dia/proyecto con advertencias (no bloqueo)
- Dashboard basico de usuario con listado de imputaciones
- Exportacion de reporte XLSX por secciones (imputaciones, usuarios, proyectos, auditoria)

## Ejecutar frontend (verificado)

```powershell
Set-Location "C:\Proyectos\ProgramaPaImputar\frontend"
npm install
npm run dev
```

Build de frontend (verificado):

```powershell
Set-Location "C:\Proyectos\ProgramaPaImputar\frontend"
npm run build
```

## Ejecutar backend

El backend requiere `PostgreSQL` y variables de entorno. Puedes usar Docker Compose para levantar todo.

```powershell
Set-Location "C:\Proyectos\ProgramaPaImputar"
docker compose up --build
```

> Nota: en este entorno no se pudo validar el arranque de Docker daemon, por eso no se ejecutaron aqui los contenedores.

### Build Gradle desde la raiz

Tambien puedes lanzar el build del backend sin entrar a `backend/`:

```powershell
Set-Location "C:\Proyectos\ProgramaPaImputar"
gradle build
```

Este comando delega al build real en `backend/`.

## Variables de entorno

Base en `.env.example`:

- `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`
- `JWT_SECRET`, `JWT_EXPIRATION`
- `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD`
- `SMTP_RESTRICT_DOMAIN`, `SMTP_CORPORATE_DOMAIN`
- `FRONTEND_URL`

## Endpoints principales

- Auth: `/api/auth/*`
- Usuarios: `/api/users/*`
- Jerarquia: `/api/hierarchy/*`
- Proyectos: `/api/projects/*`
- Imputaciones: `/api/time-entries/*`
- Auditoria: `/api/audit/*`
- Reportes: `/api/reports/export`

## Nota sobre reportes

El requisito de "pestanas" se implementa en formato `XLSX` (Excel), ya que `CSV` no soporta multiples hojas en un unico archivo.
