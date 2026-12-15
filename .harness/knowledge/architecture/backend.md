# Backend Technical Architecture Knowledge (`backend/`)

Load this file **only** when working on `backend/` or `shared-contract` tasks. Authoritative specs: `openspec/changes/define-tagsflow-ai-cloud-mvp/design.md` and `openspec/changes/establish-backend-foundation/`.

---

## 1. Modular Monolith & Hexagonal Package Layout
- **Coordinates & root package:** `com.tagsflow:tagsflow-backend`, root package `com.tagsflow.backend`.
- **11 Spring Modulith modules (9 business + 2 technical):**
  - 9 hexagonal business modules: `identity`, `workspace`, `project`, `workitem`, `catalog`, `insights`, `ai`, `migration`, `audit`.
  - 2 technical modules: `shared` (`ApplicationModule.Type.OPEN`, genuine cross-cutting primitives ONLY — NEVER business rules or shortcuts) and `configuration` (cross-cutting infrastructure wiring, no business domain layer).
- **Module boundary rules:**
  - Every module declares `package-info.java` with `@ApplicationModule`. Inter-module public APIs live at the module root or in explicitly annotated `@NamedInterface` packages (never exposing `adapter.out` or JPA entities).
  - Each of the 9 business modules follows lightweight hexagonal seams:
    - `domain`: entities, value objects, invariants, ports — **MUST NOT import Spring, JPA/Jakarta Persistence, Jackson, HTTP/Servlet, Keycloak, Groq, or PostgreSQL**.
    - `application`: transactional use cases coordinating domain rules and ports.
    - `adapter.in`: REST controllers (`/api/v1`), OpenAPI DTOs, request validation, RFC 9457 error mapping.
    - `adapter.out`: JPA entities/repositories, PostgreSQL persistence, Keycloak/Groq HTTP clients, AES-256-GCM crypto, clock.
  - Enforce inter-module boundaries with **Spring Modulith** (`ApplicationModules.verify()`) AND intra-module domain purity with **ArchUnit** (`allowEmptyShould(true)` for empty Phase 2 packages + negative fixture tests in `src/test/java`).

---

## 2. Approved Compatibility Gate Matrix (Strict — No Silent Drift)
| Component | Approved Version / Rule |
| --- | --- |
| **Runtime & Build** | Java `17` + Maven Wrapper (`./mvnw test` Surefire `*Test`, `./mvnw --batch-mode verify` Failsafe `*IT`) |
| **Spring Boot** | `4.1.x` target (**`4.0.5` ONLY** after documented compatibility-gate failure with recorded evidence; fallback decision may document coupled Spring Modulith / JUnit BOM alignment) |
| **Spring Modulith** | `2.1.x` *(aligned with Boot; if Boot falls back to 4.0.5, document compatible minor line)* |
| **Web & Contract** | Spring MVC, REST `/api/v1`, OpenAPI `3.1`, `springdoc-openapi` `3.0.3` or compatible `3.x` for Boot 4.1.x/Jackson 3, `openapi-generator-maven-plugin` `>= 7.20.0` (`useSpringBoot4=true`, `openApiNullable=false`), Jackson `3` (`tools.jackson.*`) |
| **Persistence** | PostgreSQL `18.x` *(Docker volume at `/var/lib/postgresql`, `pg_isready` healthcheck, separate `tagsflow` + `keycloak` DBs)*, Spring Data JPA / Hibernate, Flyway (`flyway-core` + `flyway-database-postgresql`, compatibility-probed in Phase 2) |
| **Identity** | Keycloak `26.7.x` *(minimum `26.7.5`, pinned exact tag; OIDC Authorization Code + PKCE; Spring Boot confidential BFF; Spring Session JDBC on PostgreSQL planned for Phase 4; Vite same-origin proxy in local dev)* |
| **Testing** | JUnit `6.1.x` (or Boot 4.1.x BOM-managed JUnit 6), AssertJ, Mockito, **PostgreSQL Testcontainers** (NEVER H2), WireMock (external HTTP only), Spring Modulith + ArchUnit |
| **Observability** | Actuator (closed by default: `health` only, `show-details=never`, probes enabled), Micrometer, structured JSON logging with `correlationId`, OpenTelemetry preparation (no local Jaeger/Tempo containers) |

---

## 3. API, Persistence, Concurrency & Idempotency Rules
- **Contract-first OpenAPI 3.1:** Canonical spec owned under `backend/`; `frontend/` consumes a synchronized snapshot. Swagger UI enabled only in dev/staging, disabled/protected in production.
- **Strict model separation:** HTTP DTOs ≠ Domain Models ≠ JPA Entities. JPA entities MUST NEVER be exposed in REST responses.
- **Types:** External IDs = `UUID`; timestamps = UTC (`Instant` / `TIMESTAMPTZ`); business dates = `LocalDate` (`DATE`). Relational foreign keys & join tables (never persisted ID arrays).
- **Errors:** RFC 9457 Problem Details with stable machine-readable error code, `correlationId`, and `fieldErrors` — zero stack traces, SQL, or secrets.
- **Optimistic locking & invariants:** Mutable aggregates carry `version`; relevant mutations (including Global Kanban status moves and checklist updates via parent `Task`/`Subtask`) require `expectedVersion` and return HTTP `409` `RESOURCE_VERSION_CONFLICT`. Workspace capacity (`ACTIVE` + non-expired/non-revoked `INVITED` <= 20) and `>= 1 OWNER` invariants serialize per workspace via PostgreSQL `SELECT ... FOR UPDATE` on `workspaces`. `WorkspaceMembership` is the canonical collaborator target (nullable `appUserId` while `INVITED`); `WorkspaceInvitation` holds the single-use hashed token/expiry lifecycle.
- **Transactions & idempotency:** Aggregate operations (e.g., project + work items, membership removal + assignment cleanup, accepted AI batches, `LocalDataImport`) are `@Transactional`. Accepted AI batches and `LocalDataImport` require `Idempotency-Key` (identical retry returns original outcome; conflicting reuse rejected safely).

---

## 4. Security, Diagnostics & Operations
- **IDOR prevention:** Scope every query and mutation by `workspaceId` + project membership in the DB query; unknown or out-of-scope workspace/project UUIDs return `404 RESOURCE_NOT_FOUND` (reserving `403 FORBIDDEN` for insufficient role inside an authorized workspace/project).
- **Rate limiting:** Bounded in-memory limiter (token-bucket behind an application port, zero Redis for 1 instance) applied on login/session, invitation create/accept, credential write/test, imports, batch AI, and expensive summaries (reject BEFORE decrypting BYOK keys or calling Groq).
- **BYOK crypto:** `AIProviderCredential` encrypted with AES-256-GCM under env master key, write-only over HTTP, decrypted only inside the authorized Groq call boundary.
- **Missing-secret behavior.** `RequiredSecretsValidator` checks the bound `@ConfigurationProperties` early in startup. The `FailureAnalyzer` reports only the property names of missing, blank, or placeholder secrets. Validation is mandatory in `prod` and opt-in in other profiles through `tagsflow.security.strict-secrets=true`.
- **Local dev & testing split:** Docker Compose provides PostgreSQL 18.x (volume `/var/lib/postgresql`, separate `tagsflow` and `keycloak` DBs) and Keycloak 26.7.x (`>= 26.7.5`) with `.env` variables and `.env.example` placeholders. Surefire (`*Test.java`, fast no-Docker TDD) + Failsafe (`*IT.java`, Testcontainers in `./mvnw verify`).
- **Phase 2 scope boundary (`establish-backend-foundation`):** Establishes bootstrap, 9+2 module seams, compatibility gate evidence (including Flyway + PG 18 & OpenAPI Generator `>= 7.20.0`), Testcontainers/Compose, profiles/`FailureAnalyzer`, and closed-by-default Actuator/logging — **NO** business entities, functional endpoints, Flyway business tables, or Keycloak auth flows yet.
