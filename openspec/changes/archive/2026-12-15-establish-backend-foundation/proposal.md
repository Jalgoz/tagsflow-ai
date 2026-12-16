## Why

`backend/` inside the `Jalgoz/tagsflow-ai` monorepo needs a reproducible, independently verifiable technical foundation before it can own the Cloud MVP HTTP contract or business capabilities. Phase 2 establishes that foundation and proves the approved dependency combination is viable without quietly changing the Cloud product contract.

## What Changes

- Establish the Java 17/Spring Boot modular-monolith foundation under `backend/` (`com.tagsflow:tagsflow-backend`, root package `com.tagsflow.backend`), including Maven Wrapper with Surefire/Failsafe test separation, 11 module boundaries (9 business modules + `shared` open module + `configuration`), lightweight hexagonal conventions, safe profile/configuration boundaries, and a testable bootstrap structure.
- Define and verify the approved compatibility gate: Spring Boot 4.1.x target; Spring Boot 4.0.5 only as a documented fallback (allowing aligned Spring Modulith/JUnit BOM versions in the fallback decision); Spring Modulith 2.1.x; JUnit 6.1.x (or Boot 4.1.x BOM-managed JUnit 6); PostgreSQL 18.x + Flyway PostgreSQL support; Keycloak 26.7.x (minimum `26.7.5`); `springdoc-openapi` 3.0.3 or a compatible 3.x release for Spring Boot 4.1.x and Jackson 3; `openapi-generator-maven-plugin` >= 7.20.0 (`useSpringBoot4=true`, `openApiNullable=false`); and OpenAPI 3.1.
- Require recorded evidence for interoperability among Spring Boot, `springdoc-openapi`/Swagger UI, Jackson 3, OpenAPI Generator, Flyway + PostgreSQL 18, and JUnit 6 before later phases depend on them.
- Establish quality, configuration, secret-handling, logging, and local-dependency boundaries (Docker Compose with PostgreSQL 18 `/var/lib/postgresql` volume and separate `tagsflow`/`keycloak` databases) that later focused changes must preserve.
- Preserve the Cloud MVP contract in root `openspec/`; this change does not introduce business product behavior, canonical endpoint schemas, database business tables, authentication flows, or frontend changes.

## Capabilities

### New Capabilities

- `backend-foundation`: The modular-monolith bootstrap, module-boundary conventions, configuration/secret boundaries, local-development posture, and quality baseline for future backend changes.
- `backend-compatibility-gate`: The explicit approved-version matrix and evidence gate that controls whether the backend stack may proceed or requires a documented fallback decision.

### Modified Capabilities

- None. This change derives from the Cloud MVP contract in the root OpenSpec workspace.

## Impact

Future implementation will add the backend build, approved dependencies, module-boundary verification, test foundations, and local dependency configuration under `backend/`. Phase 3 owns the API contract, and Phases 4–13 remain separate focused changes.
