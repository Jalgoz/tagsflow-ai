# Backend Technical Architecture Knowledge (`backend/`)

Load this file **only** when working on `backend/` or `shared-contract` tasks. Authoritative specs: `openspec/changes/define-tagsflow-ai-cloud-mvp/design.md` and `openspec/changes/establish-backend-foundation/`.

---

## 1. Modular Monolith & Hexagonal Package Layout
- **11 Spring Modulith modules:** `identity`, `workspace`, `project`, `workitem`, `catalog`, `insights`, `ai`, `migration`, `audit`, `shared`, `configuration`.
- **Module boundary rules:**
  - `shared` is an open cross-cutting module (`ApplicationModule.Type.OPEN`) containing **only** genuine technical primitives — NEVER business rules or shortcuts between modules.
  - Each business module follows lightweight hexagonal seams:
    - `domain`: entities, value objects, domain invariants, ports — **MUST NOT import Spring, JPA/Jakarta Persistence, Jackson, HTTP/Servlet, Keycloak, Groq, or PostgreSQL**.
    - `application`: transactional use cases coordinating domain rules and ports.
    - `adapter.in`: REST controllers (`/api/v1`), OpenAPI DTOs, request validation, RFC 9457 error mapping.
    - `adapter.out`: JPA entities/repositories, PostgreSQL persistence, Keycloak/Groq HTTP clients, AES-256-GCM crypto, clock.
  - Enforce inter-module boundaries with **Spring Modulith** (`ApplicationModules.verify()`) AND intra-module domain purity with **ArchUnit** (included transitively in `spring-modulith-starter-test`).

---

## 2. Approved Compatibility Gate Matrix (Strict — No Silent Drift)
| Component | Approved Version / Rule |
| --- | --- |
| **Runtime & Build** | Java `17` + Maven Wrapper (`./mvnw --batch-mode verify`) |
| **Spring Boot** | `4.1.x` target (**`4.0.5` ONLY** after documented compatibility-gate failure with recorded evidence) |
| **Spring Modulith** | `2.1.x` *(aligned with Boot; if Boot falls back to 4.0.5, document compatible minor line)* |
| **Web & Contract** | Spring MVC, REST `/api/v1`, OpenAPI `3.1`, `springdoc-openapi` `3.0.3` (or compatible patch), OpenAPI Generator, Jackson `3` (`tools.jackson.*`) |
| **Persistence** | PostgreSQL `18.x` *(note: `postgres:18` Docker image uses `/var/lib/postgresql` for `PGDATA`)*, Spring Data JPA / Hibernate, Flyway |
| **Identity** | Keycloak `26.7.x` (OIDC Authorization Code + PKCE; Spring Boot confidential BFF client) |
| **Testing** | JUnit `6.1.2` (via BOM), AssertJ, Mockito, **PostgreSQL Testcontainers** (NEVER H2), WireMock (external HTTP only), Spring Modulith + ArchUnit |
| **Observability** | Actuator (protected by default), Micrometer, structured JSON logging with `correlationId`, OpenTelemetry preparation (no local Jaeger/Tempo containers) |

---

## 3. API, Persistence, Concurrency & Idempotency Rules
- **Contract-first OpenAPI 3.1:** Canonical spec owned under `backend/`; `frontend/` consumes a synchronized snapshot. Swagger UI enabled only in dev/staging, disabled/protected in production.
- **Strict model separation:** HTTP DTOs ≠ Domain Models ≠ JPA Entities. JPA entities MUST NEVER be exposed in REST responses.
- **Types:** External IDs = `UUID`; timestamps = UTC (`Instant` / `TIMESTAMPTZ`); business dates = `LocalDate` (`DATE`). Relational foreign keys & join tables (never persisted ID arrays).
- **Errors:** RFC 9457 Problem Details with stable machine-readable error code, `correlationId`, and `fieldErrors` — zero stack traces, SQL, or secrets.
- **Optimistic locking:** Mutable aggregates carry `version`; relevant mutations require `expectedVersion` and return HTTP `409` `RESOURCE_VERSION_CONFLICT` on stale updates.
- **Transactions & idempotency:** Aggregate operations (e.g., project + work items, membership removal + assignment cleanup, accepted AI batches, `LocalDataImport`) are `@Transactional`. Accepted AI batches and `LocalDataImport` require `Idempotency-Key` (identical retry returns original outcome; conflicting reuse rejected safely).

---

## 4. Security, Diagnostics & Operations
- **IDOR prevention:** Scope every query and mutation by `workspaceId` + project membership in the DB query; unauthorized/cross-workspace UUIDs return safe denial/not-found without revealing existence.
- **Rate limiting:** Applied on login/session, invitation create/accept, credential write/test, imports, batch AI, and expensive summaries (reject BEFORE decrypting BYOK keys or calling Groq).
- **BYOK crypto:** `AIProviderCredential` encrypted with AES-256-GCM under env master key, write-only over HTTP, decrypted only inside the authorized Groq call boundary.
- **Missing-secret behavior:** Fail fast and safely on startup/config validation without echoing secret values.
- **Local dev & testing split:** Docker Compose provides PostgreSQL 18.x and Keycloak 26.7.x with non-secret `.env.example` placeholders. Prefer Surefire (`*Test.java`, fast no-Docker TDD) + Failsafe (`*IT.java`, Testcontainers in `./mvnw verify`).
- **Phase 2 scope boundary (`establish-backend-foundation`):** Establishes bootstrap, module seams, compatibility gate evidence, Testcontainers/Compose, and safe Actuator/logging — **NO** business entities, functional endpoints, Flyway business tables, or Keycloak auth flows yet.
