# Imputeitor frontend

SPA en React 19 + TypeScript + Vite. Cubre login, activación de cuenta, recuperación de contraseña,
imputación de horas, vista de equipo, aprobaciones, administración y exportación de informes.

## Ejecutar en desarrollo

```bash
npm ci
npm run dev
```

Vite sirve en `http://localhost:5173` y proxya `/api` a `http://localhost:8080`. No es necesario
configurar CORS.

## Build de producción

```bash
npm run build
```

El bundle usa el mismo origen por defecto (`VITE_API_BASE_URL` vacío). En el despliegue, Nginx
sirve la SPA y proxya `/api` al backend. Para apuntar a otro backend, definir
`VITE_API_BASE_URL` en el build.

## Variables

- `VITE_API_BASE_URL`: opcional; si está vacío se usa el mismo origen.

## Rutas de acceso por query string

La SPA no usa router. Los enlaces de email se resuelven con:

- Activación: `/?view=activate&token=...`
- Recuperación: `/?view=reset&token=...`
- Solicitud pública de activación: `/?view=activate-request` (también accesible con el botón
  "Primer acceso / Activar cuenta" del login).

## Calidad

```bash
npm run lint
npm run build
```
