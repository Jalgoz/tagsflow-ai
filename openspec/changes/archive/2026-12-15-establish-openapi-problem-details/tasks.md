# Implementation Tasks: Phase 3 — OpenAPI 3.1, Problem Details, and Swagger (`establish-openapi-problem-details`)

Organizado en slices modulares dependientes (1–5 archivos cohesivos por slice) para ejecución con TDD estricto, preservando `frontend/src/` en modo local-first y sin introducir endpoints ni tablas de negocio.

---

## Slice 1 — Contrato canónico OpenAPI 3.1 y generación de modelos DTO (`backend`)

- [x] **1.1** Crear `backend/src/main/resources/openapi/tagsflow-api-v1.yaml`:
  - Declarar `openapi: 3.1.0`, `info` (`TagsFlow AI Cloud API`, `1.0.0`), `servers: [{ url: /api/v1 }]` y `paths: {}` (sin endpoints ficticios ni de negocio).
  - Definir `components/schemas` reutilizables: `ProblemDetail`, `ProblemFieldError`, `ApiErrorCode`, `Uuid`, `UtcTimestamp`, `BusinessDate`, `ProjectStatus`, `WorkItemStatus`, `Priority`, `AiProviderType`, `VersionedResource`, `ExpectedVersion`.
  - Definir `components/headers` (`X-Correlation-Id`), `components/parameters` (`IdempotencyKeyHeader`) y `components/responses` RFC 9457 (`400`, `401`, `403`, `404`, `405`, `409`, `415`, `422`, `429`, `500`, `501`, `502`).
  - Verificar ausencia total de secretos, tokens o ejemplos sensibles.
- [x] **1.2** Actualizar `backend/pom.xml`:
  - Añadir la ejecución `generate-canonical-openapi-models` en `openapi-generator-maven-plugin` (`7.28.0`, fase `generate-sources`) apuntando a `src/main/resources/openapi/tagsflow-api-v1.yaml` con `generateModels=true`, `generateApis=false`, `generateSupportingFiles=false`, `modelPackage=com.tagsflow.backend.shared.contract.model`, `output=${project.build.directory}/generated-sources/openapi`, `useSpringBoot4=true`, `openApiNullable=false`, `useJakartaEe=true`.
  - Conservar intacta la ejecución de prueba `generate-openapi-compat-probe` de Phase 2.
- [x] **1.3** Crear `backend/src/test/java/com/tagsflow/backend/CanonicalOpenApiContractTest.java`:
  - Verificar que `tagsflow-api-v1.yaml` es OpenAPI `3.1.x`, tiene `paths` vacío (cero endpoints `/api/v1` prematuros), define todos los esquemas/enumeraciones/parámetros obligatorios y no contiene patrones de secretos.
  - Verificar que los DTOs generados compilan con `jakarta.validation.*` (sin `javax.*` ni `JsonNullable`) y serializan/deserializan correctamente con Jackson 3 (`ProblemDetail`, `BusinessDate`, `UtcTimestamp`, enumeraciones cerradas).

---

## Slice 2 — Primitivas transversales de error y catálogo `ApiErrorCode` (`backend/shared`)

- [x] **2.1** Crear `backend/src/main/java/com/tagsflow/backend/shared/error/ApiErrorCode.java`:
  - Enum Java puro (sin imports de Spring/Jackson/Servlet/JPA) con el catálogo completo definido en `design.md` (`VALIDATION_ERROR`, `MALFORMED_REQUEST`, `UNAUTHENTICATED`, `FORBIDDEN`, `RESOURCE_NOT_FOUND`, `METHOD_NOT_ALLOWED`, `RESOURCE_VERSION_CONFLICT`, `WORKSPACE_CAPACITY_EXCEEDED`, `IDEMPOTENCY_KEY_CONFLICT`, `CONFLICT`, `UNSUPPORTED_MEDIA_TYPE`, `BUSINESS_RULE_VIOLATION`, `RATE_LIMIT_EXCEEDED`, `INTERNAL_SERVER_ERROR`, `PROVIDER_NOT_IMPLEMENTED`, `UPSTREAM_SERVICE_ERROR`), su `httpStatus` (`int`), `defaultTitle` seguro y URI `urn:tagsflow:problem:<slug>`.
- [x] **2.2** Crear `backend/src/main/java/com/tagsflow/backend/shared/error/FieldViolation.java`:
  - Record Java inmutable `(String field, String message, String code)` con validación defensiva básica (`field` y `message` no nulos).
- [x] **2.3** Crear `backend/src/main/java/com/tagsflow/backend/shared/error/TagsflowException.java`:
  - Excepción `RuntimeException` Java pura con `ApiErrorCode`, `safeDetail` y `List<FieldViolation>` inmutable, más factorías estáticas expresivas (`notFound`, `forbidden`, `unauthenticated`, `versionConflict`, `domainValidation`, `workspaceCapacityExceeded`, `idempotencyKeyConflict`, `conflict`, `rateLimitExceeded`, `providerNotImplemented`, `upstreamError`).
- [x] **2.4** Crear `backend/src/test/java/com/tagsflow/backend/shared/error/ApiErrorCodeTest.java`:
  - Verificar unicidad de slugs URI, rangos HTTP válidos (4xx/5xx), sincronía 1:1 con el enum `ApiErrorCode` del contrato OpenAPI 3.1 y comportamiento inmutable de `TagsflowException` / `FieldViolation`.

---

## Slice 3 — Manejador global RFC 9457 Problem Details y redacción zero-leak (`backend/configuration`)

- [x] **3.1** Crear `backend/src/main/java/com/tagsflow/backend/configuration/error/ProblemDetailFactory.java`:
  - Construir `ResponseEntity<ProblemDetail>` con `Content-Type: application/problem+json`, `type`, `title`, `status`, `detail` (sanitizado con `SensitiveDataRedactor.redact(...)`), `instance` (solo `request.getRequestURI()`, sin *query string*), `code`, `correlationId` (reutilizando `MDC` de `CorrelationContext`/`CorrelationIdFilter`) y `fieldErrors` (solo cuando no está vacío, sin valores rechazados).
- [x] **3.2** Crear `backend/src/main/java/com/tagsflow/backend/configuration/error/GlobalProblemDetailsExceptionHandler.java`:
  - `@RestControllerAdvice` que traduce `TagsflowException`, `MethodArgumentNotValidException`, `HandlerMethodValidationException`, `ConstraintViolationException`, `HttpMessageNotReadableException`, `MethodArgumentTypeMismatchException`, `MissingServletRequestParameterException`, `MissingRequestHeaderException`, `HttpRequestMethodNotSupportedException`, `HttpMediaTypeNotSupportedException`, `NoResourceFoundException`, `DataAccessException` y `Exception` a RFC 9457.
  - Garantizar mensajes genéricos fijos (sin `ex.getMessage()`, SQL, nombres de clases ni *stack traces*) en JSON malformado, errores de persistencia y errores inesperados; registrar el fallo sanitizado en log con `correlationId`.
- [x] **3.3** Crear `backend/src/test/java/com/tagsflow/backend/ProblemDetailsErrorContractTest.java`:
  - Pruebas MockMvc con un controlador *fixture* exclusivamente en `src/test/java` cubriendo: `400` Bean Validation (`fieldErrors` sin eco de `gsk_...` o secretos), `400` JSON malformado, `401`, `403`, `404` anti-IDOR (indistinguible para UUID inexistente/ajeno), `405`, `409 RESOURCE_VERSION_CONFLICT`, `409 WORKSPACE_CAPACITY_EXCEEDED`, `409 IDEMPOTENCY_KEY_CONFLICT`, `415`, `422 BUSINESS_RULE_VIOLATION`, `429`, `500` excepción inesperada y `DataIntegrityViolationException` (cero SQL/stack traces), `501 PROVIDER_NOT_IMPLEMENTED`, `502 UPSTREAM_SERVICE_ERROR`, propagación de `X-Correlation-Id` y ausencia de *query string* en `instance`.

---

## Slice 4 — Exposición de Swagger UI y OpenAPI gobernada por perfil (`backend/configuration` + perfiles)

- [x] **4.1** Crear `backend/src/main/java/com/tagsflow/backend/configuration/openapi/OpenApiExposureProperties.java` y `backend/src/main/java/com/tagsflow/backend/configuration/openapi/OpenApiDocumentationConfiguration.java`:
  - `@ConfigurationProperties(prefix = "tagsflow.openapi")` con `boolean serveCanonicalSpec` (por defecto `false`).
  - Registrar metadatos `OpenAPI` cuando `springdoc.api-docs.enabled=true` y el `ResourceHandler` que sirve `classpath:/openapi/tagsflow-api-v1.yaml` en `/openapi/tagsflow-api-v1.yaml` únicamente cuando `tagsflow.openapi.serve-canonical-spec=true`.
- [x] **4.2** Actualizar perfiles en `backend/src/main/resources/`:
  - `application.yml` y `application-prod.yml`: confirmar cerrado por defecto (`springdoc.api-docs.enabled=false`, `springdoc.swagger-ui.enabled=false`, `tagsflow.openapi.serve-canonical-spec=false`) y Actuator cerrado (`health` sin detalles).
  - `application-local.yml` y crear `application-staging.yml`: habilitar `springdoc.api-docs.enabled=true`, `springdoc.api-docs.version=openapi_3_1`, `springdoc.swagger-ui.enabled=true`, `springdoc.swagger-ui.url=/openapi/tagsflow-api-v1.yaml` y `tagsflow.openapi.serve-canonical-spec=true` manteniendo Actuator cerrado.
- [x] **4.3** Crear `backend/src/test/java/com/tagsflow/backend/SwaggerExposureProfilesTest.java`:
  - Verificar que en perfiles `local` y `staging` responden `200` `/swagger-ui/index.html`, `/v3/api-docs` y `/openapi/tagsflow-api-v1.yaml` (conteniendo el contrato OpenAPI 3.1 sin secretos).
  - Verificar que en perfil por defecto y en `prod` los tres endpoints están deshabilitados (`404`), mientras `/actuator/health` sigue mínimo y el manejo RFC 9457 continúa operativo.

---

## Slice 5 — Snapshot sincronizado en `frontend/` y verificación de deriva (`shared-contract`)

- [x] **5.1** Crear `scripts/openapi/sync-contract.mjs`:
  - Script Node.js puro (sin dependencias externas) con soporte `--sync` (copia `backend/src/main/resources/openapi/tagsflow-api-v1.yaml` → `frontend/contracts/tagsflow-api-v1.yaml` con fin de línea LF) y `--check` (verifica igualdad exacta byte a byte con LF normalizado y falla con mensaje accionable si hay deriva).
- [x] **5.2** Generar `frontend/contracts/tagsflow-api-v1.yaml` ejecutando `node scripts/openapi/sync-contract.mjs --sync` (sin modificar `frontend/src/` ni `frontend/package.json`).
- [x] **5.3** Crear `scripts/openapi/sync-contract.test.mjs`:
  - Pruebas unitarias (`node:test`) verificando `--check` en estado sincronizado y detección de deriva cuando el snapshot difiere o falta.

---

## Slice 6 — Verificación integral y auditoría de alcance (sin ediciones de código productivo)

- [x] **6.1** Ejecutar desde `backend/`: `.\mvnw.cmd --batch-mode verify` (o Git Bash `./mvnw --batch-mode verify`) y confirmar paso completo de Surefire (`*Test`), Failsafe (`*IT`), `ModulithArchitectureTest` y `DomainPurityRules`.
- [x] **6.2** Ejecutar `node scripts/openapi/sync-contract.mjs --check` y `node --test scripts/openapi/sync-contract.test.mjs`.
- [x] **6.3** Ejecutar desde `frontend/`: `npm run lint`, `npm run test`, `npm run build` confirmando cero regresiones del modo local-first.
- [x] **6.4** Ejecutar desde la raíz: `openspec validate "establish-openapi-problem-details" --strict` y `openspec validate --all --strict`.
