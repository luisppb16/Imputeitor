# Frontend Imputeitor

SPA en React + TypeScript con dashboard estilo backoffice para gestionar la aplicacion.

## Modulos del backoffice

- Resumen (KPIs basicos)
- Imputaciones (carga y consulta)
- Reportes XLSX
- Usuarios (crear, editar, activar/desactivar, reset password)
- Proyectos (crear y editar)
- Jerarquia (crear/eliminar relaciones)
- Auditoria (configuracion y consulta de eventos)
- Configuracion global de horas semanales

> Los modulos de administracion se muestran solo para usuarios con rol `ADMIN`.

## Variables de entorno

Archivo `frontend/.env` (basado en `frontend/.env.example`):

- `VITE_LOCALHOST`: host por defecto para construir URL de API
- `VITE_API_BASE_URL`: si se define, tiene prioridad total (ej. `http://192.168.1.30:8080`)

## Ejecutar en desarrollo

```powershell
Set-Location "C:\Proyectos\Imputeitor\frontend"
Copy-Item ".env.example" ".env" -Force
npm install
npm run dev
```

## Build de produccion

```powershell
Set-Location "C:\Proyectos\Imputeitor\frontend"
npm run build
npm run preview
```
