@echo off
REM Script para levantar los servicios de Imputeitor sin docker-compose
REM Levanta PostgreSQL, Maildev, Backend y Frontend

set "$LOCALHOST=192.168.1.30"

echo Starting Imputeitor services...

REM Crear red Docker si no existe
docker network create imputeitor-net 2>nul

REM PostgreSQL
echo Levantando PostgreSQL...
docker run -d ^
  --name imputar-postgres ^
  --network imputeitor-net ^
  -e POSTGRES_DB=imputar ^
  -e POSTGRES_USER=imputar ^
  -e POSTGRES_PASSWORD=imputar_password ^
  -p 5432:5432 ^
  -v postgres_data:/var/lib/postgresql/data ^
  postgres:18-alpine

timeout /t 3 /nobreak

REM Maildev
echo Levantando Maildev...
docker run -d ^
  --name imputar-maildev ^
  --network imputeitor-net ^
  -p 1025:1025 ^
  -p 1080:1080 ^
  maildev/maildev:2.1.0

echo.
echo Servicios levantados exitosamente!
echo.
echo PostgreSQL: %$LOCALHOST%:5432
echo Maildev: http://%$LOCALHOST%:1080
echo.
echo Nota: Backend y Frontend requieren docker-compose o estar compilados manualmente.

