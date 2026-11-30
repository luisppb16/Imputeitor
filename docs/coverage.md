# Cobertura

## Política

- **Gate global** en `check` (`jacocoTestCoverageVerification`):
    - Líneas ≥ 98 %.
    - Ramas ≥ 89 %.
- **Reglas por paquete** (ramas):
    - `com/imputar/identity/application` ≥ 93 %.
    - `com/imputar/timetracking/application` ≥ 87 %.
    - `com/imputar/projects/application` ≥ 90 %.
    - `com/imputar/reporting/application` ≥ 87 %.
    - `com/imputar/shared/infrastructure/security` ≥ 88 %.
- Los umbrales se calculan sobre unitarios y, si existe `build/jacoco/integrationTest.exec`, también sobre integración
  (JaCoCo fusiona ambos).
- **Ratchet** en `.coverage-ratchet.json`: 99,00 % de líneas y 90,75 % de ramas (unitarios + integración). El build
  falla si cualquiera baja más de 0,01 puntos.

## Comandos

```bash
./gradlew test                                   # unitarios
./gradlew integrationTest                        # integración (Postgres + Maildev)
./gradlew jacocoTestReport                       # informe fusionado si existe integrationTest.exec
./gradlew check                                  # gate global y por paquete
./gradlew coverageRatchet                        # falla si la cobertura baja
./gradlew coverageRatchetUpdate                  # actualiza el baseline tras una mejora revisada
```

El ratchet está calculado sobre la fusión (unitarios + integración): ejecuta `integrationTest` antes de
`coverageRatchet` o `coverageRatchetUpdate` para no comparar contra un informe parcial.

El informe HTML queda en `build/reports/jacoco/test/html/index.html` y el XML/CSV junto a él.

## Exclusiones de JaCoCo

| Patrón                                                       | Motivo                                                                                                             |
|--------------------------------------------------------------|--------------------------------------------------------------------------------------------------------------------|
| `com/imputar/ImputeitorApplication*`                         | Arranque de Spring Boot.                                                                                           |
| `com/imputar/**/application/dto/**`                          | DTOs de datos; se validan con Bean Validation y los IT.                                                            |
| `com/imputar/**/domain/model/**`                             | Entidades JPA y boilerplate de Lombok; las transiciones simples tienen tests propios y los flujos se cubren en IT. |
| `com/imputar/**/domain/repository/**`                        | Interfaces de Spring Data; sin lógica propia.                                                                      |
| `com/imputar/**/infrastructure/web/**`                       | Adaptadores finos; el contrato HTTP se cubre con los IT.                                                           |
| `com/imputar/shared/infrastructure/security/SecurityConfig*` | Configuración de seguridad; se ejerce en los IT.                                                                   |
| `com/imputar/shared/domain/BaseEntity*`                      | Clase base de entidades.                                                                                           |
| `com/imputar/shared/infrastructure/web/ApiResponse*`         | Contenedor de respuesta.                                                                                           |

Cada exclusión debe justificarse aquí antes de añadirse; no se excluyen servicios de aplicación, dominio con lógica ni
seguridad.

## Huecos por riesgo

Cobertura actual: **99,00 % de líneas y 90,75 % de ramas** (unitarios + integración).

- `TimeTrackingApplicationService`: 89,1 % de ramas. Reglas de horas y estados; prioridad alta si se añaden transiciones
  o validaciones nuevas.
- `ReportApplicationService`: 87,8 % de ramas (99,3 % de líneas) y `PdfPainter` 90,6 %. Los IT cubren formatos,
  secciones y paginación; quedan ramas de pintado y filas irregulares.
- `ProjectApplicationService`: 91,7 % de ramas.
- `shared/infrastructure/security`: `JwtTokenProvider` al 100 % de ramas y `JwtAuthFilter` al 93,75 %. Cubierto por
  `SecurityBehaviorIT` y tests unitarios; revisar al cambiar el filtro.
- `AccountActivationService`, `UserApplicationService` y `AuthApplicationService`: por encima del 93 % de ramas.
- Frontend: 19 tests con Vitest y 5 E2E con Playwright; todavía no hay gate de cobertura de frontend.

## Siguiente paso

- Mutation testing con **PIT (pitest)** sobre `identity/application`, `timetracking/application` y
  `reporting/application` para medir la calidad de las aserciones, no solo la ejecución. No está configurado en esta
  entrega.
- Publicar el delta de cobertura por PR (Codecov o un comentario sticky) si el repositorio empieza a trabajar con pull
  requests.
