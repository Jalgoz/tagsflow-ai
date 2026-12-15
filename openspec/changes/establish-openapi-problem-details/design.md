# Technical Design: Phase 3 — OpenAPI 3.1, Problem Details, and Swagger (`establish-openapi-problem-details`)

## 1. Escala objetivo y restricciones reales

- **Escala real de TagsFlow AI Cloud MVP:** monolito modular para equipos técnicos pequeños (≤20 membresías combinadas `ACTIVE` + `INVITED` por workspace, ~50–100 usuarios concurrentes iniciales, una sola región, una sola instancia de aplicación y bajo coste operativo).
- **Restricciones duras de esta fase:**
  - **Sin endpoints de negocio ni tablas de negocio:** Phase 3 establece únicamente el contrato canónico OpenAPI 3.1, el sobre de error RFC 9457 (*Problem Details*) y la exposición de Swagger UI gobernada por perfil. La autenticación Keycloak BFF queda en Phase 4 y los recursos de negocio en Phases 5–11.
  - **Compatibilidad ya verificada en Phase 2:** Java `17`, Spring Boot `4.1.3`, Spring Modulith `2.1.3`, Jackson `3` (`tools.jackson.*`), `springdoc-openapi-starter-webmvc-ui` `3.3.0`, `openapi-generator-maven-plugin` `7.28.0` (`useSpringBoot4=true`, `openApiNullable=false`, `useJakartaEe=true`).
  - **Frontend intacto:** `frontend/src/` sigue operando en modo local-first (`tagsflow_ai_db_v1`) sin adaptadores HTTP ni cambios de UI; la rama `standalone` de GitHub Pages permanece libre de dependencias backend.
  - **Cero fugas de diagnóstico (*zero-leak diagnostics*):** nunca exponer *stack traces*, SQL, nombres de clases/tablas internas, cookies, tokens OIDC/CSRF, claves BYOK (`gsk_...`), ni prompts/respuestas de IA en respuestas de error ni en la documentación OpenAPI/Swagger.

---

## 2. Decisión recomendada y el porqué

### 2.1 Contrato OpenAPI 3.1 *contract-first* sin endpoints ficticios (Respuesta a Pregunta Abierta #3)

- **Archivo canónico único:** `backend/src/main/resources/openapi/tagsflow-api-v1.yaml` (`openapi: 3.1.0`, `servers: [{ url: /api/v1 }]`).
- **Sin endpoints falsos en Phase 3:** En Phase 3 `paths: {}` queda vacío de forma intencional y válida en OpenAPI 3.1.0. Así evitamos introducir controladores de prueba en `src/main/java` (preservando la regla de `ModulithArchitectureTest` que prohíbe `@RestController` prematuros) y anclamos el contrato en `components` reutilizables:
  - `components/schemas`: `ProblemDetail`, `ProblemFieldError`, `ApiErrorCode`, `Uuid`, `UtcTimestamp`, `BusinessDate`, `ProjectStatus` (`active`, `paused`, `completed`), `WorkItemStatus` (`backlog`, `todo`, `in_progress`, `blocked`, `review`, `done`), `Priority` (`low`, `medium`, `high`, `urgent`), `AiProviderType` (`groq`, `openai`, `anthropic`), `VersionedResource` (`version`) y `ExpectedVersion` (`expectedVersion`).
  - `components/headers`: `X-Correlation-Id`.
  - `components/parameters`: `IdempotencyKeyHeader` (`Idempotency-Key`, *idempotencia*: cabecera que permite reintentar una operación crítica sin duplicar registros).
  - `components/responses`: respuestas estándar RFC 9457 (`BadRequestProblem`, `UnauthorizedProblem`, `ForbiddenProblem`, `NotFoundProblem`, `ConflictProblem`, `UnprocessableEntityProblem`, `TooManyRequestsProblem`, `InternalServerErrorProblem`, `NotImplementedProblem`, `BadGatewayProblem`).
- **Generación de DTOs compartidos en compilación:** Se añade una ejecución Maven (`generate-canonical-openapi-models` en `generate-sources`) usando `openapi-generator-maven-plugin` `7.28.0` con `generateModels=true` y `generateApis=false` hacia `target/generated-sources/openapi` bajo el paquete `com.tagsflow.backend.shared.contract.model`. Al estar dentro del módulo `shared` (`ApplicationModule.Type.OPEN`), las capas `adapter.in` de los 9 módulos de negocio podrán reutilizar los DTOs del contrato sin duplicarlos y sin romper la pureza de `domain`. No se commitean archivos generados.
- **Snapshot sincronizado en `frontend/` con verificación determinista de deriva (*drift*):**
  - El snapshot descendente vive en `frontend/contracts/tagsflow-api-v1.yaml` (fuera de `frontend/src/` para no afectar el bundle local-first ni `standalone`).
  - El script `scripts/openapi/sync-contract.mjs` (Node.js puro, sin nuevas dependencias npm) provee `--sync` (copia el YAML canónico normalizando fin de línea LF) y `--check` (falla con código distinto de cero si el snapshot falta o difiere del canónico).

### 2.2 Sobre de error RFC 9457 (*Problem Details*) y separación `shared` vs `configuration`

- **RFC 9457 (*Problem Details*):** estándar HTTP (`Content-Type: application/problem+json`) que estructura todos los errores con campos fijos (`type`, `title`, `status`, `detail`, `instance`) más extensiones propias de TagsFlow (`code`, `correlationId`, y `fieldErrors` en errores de validación).
- **Separación estricta entre módulos Spring Modulith:**
  - **`com.tagsflow.backend.shared.error` (módulo `shared`, `OPEN`, Java puro):**
    - `ApiErrorCode` (enum con código estable, estado HTTP como `int`, título seguro por defecto y URI `urn:tagsflow:problem:<slug>`).
    - `FieldViolation` (record inmutable `(String field, String message, String code)`).
    - `TagsflowException` (excepción base `RuntimeException` con factorías estáticas expresivas como `notFound()`, `forbidden()`, `versionConflict()`, `domainValidation(...)`, `workspaceCapacityExceeded()`, `idempotencyKeyConflict()`, `rateLimitExceeded()`, `providerNotImplemented()`, `upstreamError()`).
    - **Por qué Java puro:** al no importar Spring, Jackson ni Servlet, las capas `domain` y `application` de los 9 módulos de negocio pueden lanzar errores tipados sin violar `DomainPurityRules` (ArchUnit).
  - **`com.tagsflow.backend.configuration.error` (módulo `configuration`, infraestructura HTTP):**
    - `ProblemDetailFactory`: construye el `ProblemDetail` de Spring reutilizando el `correlationId` del `MDC` establecido por `CorrelationIdFilter` (Phase 2) — nunca lo duplica — y sanitizando textos dinámicos con `SensitiveDataRedactor.redact(...)` (Phase 2). El campo `instance` usa solo `request.getRequestURI()` (nunca la *query string*, evitando filtrar `?code=` o `?token=`).
    - `GlobalProblemDetailsExceptionHandler` (`@RestControllerAdvice`): intercepta `TagsflowException`, errores de *Bean Validation* (`MethodArgumentNotValidException`, `HandlerMethodValidationException`, `ConstraintViolationException`), JSON malformado (`HttpMessageNotReadableException`), parámetros/cabeceras inválidos, método/media-type no soportado (`405`/`415`), rutas inexistentes (`NoResourceFoundException`), fallos de persistencia (`DataAccessException`) y excepciones no controladas (`Exception`).
    - **Regla anti-fugas en `fieldErrors` y fallos internos:** nunca se incluye `FieldError.getRejectedValue()` (podría contener una clave Groq `gsk_...` o contraseña). En `HttpMessageNotReadableException`, `DataAccessException` y `Exception`, el campo `detail` siempre usa un mensaje genérico fijo y nunca `ex.getMessage()`.

### 2.3 Recomendación concreta para Pregunta Abierta #1: Validación `400` vs `422`

- **Decisión recomendada:** Separar **validación sintáctica/de contrato (`400 Bad Request`)** de **validación semántica de negocio (`422 Unprocessable Content`)**, compartiendo el mismo sobre RFC 9457 y la lista `fieldErrors`:
  - **`400 Bad Request` (`VALIDATION_ERROR` / `MALFORMED_REQUEST`):** JSON malformado, tipos incorrectos, UUID/fecha/enum inválido, campos obligatorios ausentes o restricciones *Bean Validation* (`@NotBlank`, `@Size`, `@Pattern`). Se alinea de forma natural con Spring MVC y el contrato OpenAPI.
  - **`422 Unprocessable Content` (`BUSINESS_RULE_VIOLATION`):** petición sintácticamente válida que incumple una regla de dominio no concurrencial (p. ej., `dueDate < startDate`, subtarea de segundo nivel, estado inválido para la operación).
- **Trade-off explicado:** El frontend procesa ambos de forma uniforme leyendo `problem.code` y `problem.fieldErrors` (nunca textos en inglés), pero los registros de observabilidad y soporte distinguen al instante entre un cliente enviando payload roto (`400`) y un usuario topándose con una regla de dominio (`422`).

### 2.4 Recomendación concreta para Pregunta Abierta #2: Proveedor IA no soportado en Cloud MVP

- **Decisión recomendada:** Responder **`501 Not Implemented`** con código estable **`PROVIDER_NOT_IMPLEMENTED`** cuando el cliente solicita un proveedor reconocido por el contrato pero no implementado en el MVP (`openai`, `anthropic`). Si el cliente envía un valor desconocido fuera del enum `AiProviderType`, falla en el borde de esquema con `400 VALIDATION_ERROR`.
- **Trade-off explicado:** `501` comunica con precisión semántica que la capacidad está prevista pero no habilitada en esta versión (no es un error del payload del cliente como `400`/`422`), permitiendo que el frontend muestre un mensaje claro de funcionalidad no disponible en el MVP.

### 2.5 Catálogo inicial de `ApiErrorCode` (estable y acotado)

| `code` | HTTP | Uso semántico |
| --- | --- | --- |
| `VALIDATION_ERROR` | `400` | Fallos de esquema / *Bean Validation* / parámetros inválidos (`fieldErrors` poblado). |
| `MALFORMED_REQUEST` | `400` | JSON sintácticamente inválido o cuerpo ilegible (detalle genérico seguro). |
| `UNAUTHENTICATED` | `401` | Sesión BFF ausente o expirada (Phase 4+). |
| `FORBIDDEN` | `403` | Rol insuficiente dentro de un workspace/proyecto autorizado o fallo CSRF. |
| `RESOURCE_NOT_FOUND` | `404` | Recurso inexistente o UUID fuera del alcance del usuario (anti-*IDOR*, *Insecure Direct Object Reference*: evita revelar si un recurso ajeno existe). |
| `METHOD_NOT_ALLOWED` | `405` | Método HTTP no soportado en la ruta. |
| `RESOURCE_VERSION_CONFLICT` | `409` | `expectedVersion` obsoleto (*optimistic locking*: control de concurrencia que impide sobrescribir cambios ajenos). |
| `WORKSPACE_CAPACITY_EXCEEDED` | `409` | Workspace alcanzó el límite de 20 membresías `ACTIVE` + `INVITED`. |
| `IDEMPOTENCY_KEY_CONFLICT` | `409` | Reutilización de `Idempotency-Key` con payload o destino distinto. |
| `CONFLICT` | `409` | Otro conflicto de estado/unicidad de dominio. |
| `UNSUPPORTED_MEDIA_TYPE` | `415` | `Content-Type` no soportado. |
| `BUSINESS_RULE_VIOLATION` | `422` | Petición bien formada que viola una regla semántica de dominio (`fieldErrors` opcional). |
| `RATE_LIMIT_EXCEEDED` | `429` | Límite de tasa excedido. |
| `INTERNAL_SERVER_ERROR` | `500` | Fallo interno no esperado o error de persistencia sanitizado. |
| `PROVIDER_NOT_IMPLEMENTED` | `501` | Proveedor de IA reservado en el contrato pero no implementado en Cloud MVP (`openai`, `anthropic`). |
| `UPSTREAM_SERVICE_ERROR` | `502` | Fallo normalizado de Keycloak o Groq sin exponer payloads crudos. |

### 2.6 Exposición de Swagger UI y OpenAPI gobernada por perfil

- **Cerrado por defecto (`application.yml` y `application-prod.yml`):**
  - `springdoc.api-docs.enabled=false`
  - `springdoc.swagger-ui.enabled=false`
  - `tagsflow.openapi.serve-canonical-spec=false`
- **Habilitado en desarrollo (`application-local.yml`) y verificación (`application-staging.yml`):**
  - `springdoc.api-docs.enabled=true`, `springdoc.api-docs.version=openapi_3_1`
  - `springdoc.swagger-ui.enabled=true`, `springdoc.swagger-ui.url=/openapi/tagsflow-api-v1.yaml`
  - `tagsflow.openapi.serve-canonical-spec=true`
- **Por qué servir el YAML canónico en Swagger UI:** `OpenApiDocumentationConfiguration` expone `classpath:/openapi/tagsflow-api-v1.yaml` en `/openapi/tagsflow-api-v1.yaml` únicamente cuando `tagsflow.openapi.serve-canonical-spec=true` (`@ConditionalOnProperty`). Así Swagger UI renderiza exactamente el contrato canónico OpenAPI 3.1 (con sus esquemas DTO y Problem Details), evitando deriva por reflexión de controladores o exposición accidental de entidades JPA. Actuator permanece cerrado (`health` sin detalles) en todos los perfiles.

---

## 3. Alternativas consideradas y por qué se descartan ahora

1. **Code-first con anotaciones `@Schema` en controladores/entidades (descartada):**
   - Genera deriva entre documentación y contrato real, favorece acoplar DTOs con entidades JPA y obliga a levantar el runtime para obtener el snapshot del frontend. El enfoque *contract-first* con YAML canónico garantiza una única fuente de verdad desde Phase 3.
2. **Crear un endpoint ficticio `/api/v1/meta` o `/api/v1/ping` en Phase 3 (descartada):**
   - Introduce superficie HTTP artificial que no aporta valor de producto, choca con la regla de no crear endpoints prematuros y obliga a mantener o deprecar una ruta inútil. `paths: {}` en OpenAPI 3.1.0 + controladores *fixture* solo en `src/test/java` valida el pipeline completo sin ensuciar `src/main/java`.
3. **Usar `400 Bad Request` para todo (sin `422`) (descartada):**
   - Mezcla errores de contrato/deserialización con reglas de dominio válidas y reduce la claridad operativa en logs y pruebas.
4. **Usar `400` o `422` para proveedores IA no implementados (descartada):**
   - Culpa al cliente por elegir un valor legítimo del contrato reservado para futuras fases; `501 PROVIDER_NOT_IMPLEMENTED` es exacto y no ambiguo.
5. **Generar ya cliente TypeScript (`openapi-typescript`) dentro de `frontend/src/` en Phase 3 (descartada):**
   - Añadiría dependencias npm y archivos sin uso mientras `frontend/` sigue local-first, aumentando el ruido y el riesgo de filtración hacia `standalone`. Se sincroniza el snapshot YAML ahora y la generación TS se incorpora cuando Phase 4/5 introduzca el primer adaptador HTTP.
6. **Crear 10+ subclases de excepción independientes en `shared.error` (descartada):**
   - Infla el módulo `shared` con clases repetitivas de 10 líneas. Una única `TagsflowException` con factorías tipadas + `ApiErrorCode` mantiene `shared` minimalista y extensible.

---

## 4. Ruta de evolución (Trigger de escalado)

| Señal medible futura | Paso evolutivo limpio (sin reescribir el dominio) |
| --- | --- |
| **Phase 4+ añade endpoints `/api/v1/*`** | Activar `generateApis=true` (con `interfaceOnly=true`) en `openapi-generator-maven-plugin` y añadir generación TypeScript en `frontend/` consumiendo `frontend/contracts/tagsflow-api-v1.yaml`. |
| **El YAML canónico supera ~1.500–2.000 líneas** | Dividir el contrato en archivos modulares por contexto (`paths/*.yaml`, `schemas/*.yaml`) y empaquetar un único `tagsflow-api-v1.yaml` determinista en build sin cambiar la ubicación publicada ni el snapshot del frontend. |
| **Se requiere Swagger protegido en producción para soporte interno** | Mantener deshabilitado en acceso público y habilitar únicamente detrás de la futura sesión BFF con rol administrativo o red privada en Phase 4/13, sin cambiar los controladores de negocio. |
| **Necesidad de localización (i18n) de mensajes de error** | El frontend ya se apoya en `code` y `fieldErrors[].code` estables; se añaden diccionarios en cliente sin alterar el contrato HTTP. |

---

## 5. Análisis de impacto y fronteras

- **Módulos backend afectados:**
  - `shared` (`OPEN`): añade `com.tagsflow.backend.shared.error` (3 archivos Java puros) y recibe los DTOs generados en `target/generated-sources/openapi` (`com.tagsflow.backend.shared.contract.model`). Cero reglas de negocio en `shared`.
  - `configuration`: añade `com.tagsflow.backend.configuration.error` (`ProblemDetailFactory`, `GlobalProblemDetailsExceptionHandler`) y `com.tagsflow.backend.configuration.openapi` (`OpenApiExposureProperties`, `OpenApiDocumentationConfiguration`). Reutiliza `CorrelationContext`, `CorrelationIdFilter` y `SensitiveDataRedactor` de Phase 2.
  - Los 9 módulos de negocio (`identity`, `workspace`, `project`, `workitem`, `catalog`, `insights`, `ai`, `migration`, `audit`) permanecen vacíos y con `DomainPurityRules` y `ApplicationModules.verify()` intactos.
- **Impacto de contrato y API:**
  - Establece el contrato canónico `backend/src/main/resources/openapi/tagsflow-api-v1.yaml` y su snapshot `frontend/contracts/tagsflow-api-v1.yaml`.
  - Estandariza `application/problem+json`, `X-Correlation-Id`, `expectedVersion` (`409 RESOURCE_VERSION_CONFLICT`), `Idempotency-Key` (`409 IDEMPOTENCY_KEY_CONFLICT`), `Uuid`, `UtcTimestamp` y `BusinessDate`.
- **Datos, transacciones, idempotencia, seguridad y redacción:**
  - Sin cambios de base de datos ni migraciones Flyway.
  - Redacción garantizada mediante `SensitiveDataRedactor`, exclusión estricta de `rejectedValue` en `fieldErrors`, exclusión de *query strings* en `instance`, y mensajes genéricos fijos para errores SQL/internos/parser.
  - `application-prod.yml` mantiene Swagger/OpenAPI y Actuator cerrados por defecto.
- **Plan de rollback:**
  - Cambio 100% aditivo sin migraciones SQL ni cambios en `frontend/src/`. Revertir el PR o desactivar la ejecución Maven revierte el estado al baseline limpio de Phase 2 sin riesgo de pérdida de datos.

---

## 6. Dependencias y matriz aprobada

No se introduce ninguna dependencia externa nueva ni se altera la matriz aprobada y verificada en Phase 2:

| Componente | Versión / Estado | Cambio en Phase 3 |
| --- | --- | --- |
| Java | `17` | Sin cambios |
| Spring Boot | `4.1.3` | Sin cambios |
| Spring Modulith | `2.1.3` | Sin cambios |
| Jackson | `3` (`tools.jackson.*`) | Sin cambios |
| `springdoc-openapi-starter-webmvc-ui` | `3.3.0` | Ya presente en `backend/pom.xml`; se configura por perfil |
| `openapi-generator-maven-plugin` | `7.28.0` | Ya presente en `backend/pom.xml`; se añade ejecución para el contrato canónico (`useSpringBoot4=true`, `openApiNullable=false`, `useJakartaEe=true`) |
| `frontend/package.json` | React 19 / TS 6 / Vite 8 / Vitest | Sin cambios (script de sincronización usa Node.js nativo) |
