## Context

The backend component was imported from `Jalgoz/tagsflow-ai-backend` and currently contains governance. The approved Cloud MVP product contract lives in root OpenSpec and requires a Java 17 Spring Boot modular monolith, PostgreSQL, Spring Modulith, contract-first OpenAPI, and strong security boundaries. Phase 2 establishes the technical base under `backend/` for later capability changes.

The approved dependency matrix is intentionally constrained: Spring Boot 4.1.x is the target; Spring Boot 4.0.5 is the only Spring Boot fallback and only after documented compatibility failure (allowing coupled Spring Modulith and JUnit BOM version alignment within that recorded decision); Spring Modulith 2.1.x; JUnit 6.1.x (or the JUnit 6 version managed by the Spring Boot 4.1.x BOM); PostgreSQL 18.x with Flyway PostgreSQL support (`flyway-database-postgresql`); Keycloak 26.7.x (minimum `26.7.5`); `springdoc-openapi` 3.0.3 or a compatible 3.x release for Spring Boot 4.1.x and Jackson 3; `openapi-generator-maven-plugin` >= 7.20.0 (`useSpringBoot4=true`, `openApiNullable=false`); and OpenAPI 3.1. The compatibility gate must prove that the selected combination works before downstream phases build on it.

## Goals / Non-Goals

**Goals:**

- Establish a reproducible backend bootstrap under `backend/` (`com.tagsflow:tagsflow-backend`, root package `com.tagsflow.backend`) using Java 17, Maven Wrapper (Surefire `*Test` + Failsafe `*IT`), Spring Boot, and a modular-monolith layout.
- Establish explicit boundaries across 11 modules: 9 hexagonal business modules (`identity`, `workspace`, `project`, `workitem`, `catalog`, `insights`, `ai`, `migration`, `audit`) plus 2 technical modules (`shared` as `ApplicationModule.Type.OPEN` and `configuration` for cross-cutting wiring).
- Make Spring Modulith boundary verification, ArchUnit domain-purity rules, JUnit 6, AssertJ, Mockito, Flyway compatibility, and PostgreSQL Testcontainers part of the technical baseline.
- Define a compatibility-gate protocol with recorded build, test, serialization (Jackson 3), Flyway/PostgreSQL 18, generated-contract (OpenAPI 3.1 via OpenAPI Generator >= 7.20.0), and Swagger UI evidence.
- Establish safe profile/configuration structure, secret-redaction, `FailureAnalyzer` fail-fast validation, Docker Compose local dependencies, closed-by-default Actuator/observability, and rollback boundaries for later focused changes.

**Non-Goals:**

- Implementing real users, Keycloak login/session behavior, workspaces, invitations, projects, tasks, tags, AI operations, local-data migration, or business database tables.
- Publishing canonical endpoint schemas or functional REST endpoints; Phase 3 owns OpenAPI, Problem Details, and Swagger API contract work.
- Creating a production deployment, selecting a hosting vendor, assigning RPO/RTO values, or configuring production secrets.
- Replacing the root OpenSpec Cloud product contract, altering frontend behavior, or introducing excluded Cloud MVP capabilities.

## Decisions

### 1. Begin with a modular monolith, explicit 9+2 module seams, and verifiable ArchUnit rules

The backend will live in `backend/` with Maven coordinates `com.tagsflow:tagsflow-backend` and root Java package `com.tagsflow.backend`. It starts as one Spring Boot deployment with 11 named Spring Modulith modules:
- **9 hexagonal business modules:** `identity`, `workspace`, `project`, `workitem`, `catalog`, `insights`, `ai`, `migration`, `audit`. Inside each business module, `domain` holds entities, value objects, invariants, and ports; `application` coordinates transactional use cases; `adapter.in` handles HTTP or scheduled entry points; and `adapter.out` handles persistence, Keycloak, Groq, clock, and other integrations. Domain code must not import Spring, JPA, Jackson, HTTP, Keycloak, Groq, or PostgreSQL types.
- **2 technical modules:** `shared` is annotated with `@ApplicationModule(type = ApplicationModule.Type.OPEN)` and is strictly restricted to small genuine cross-cutting primitives (never business rules or cross-module shortcuts); `configuration` holds cross-cutting infrastructure wiring (`@Configuration`, properties, Actuator/logging customization) without a hexagonal business domain layer.

Each module declares a `package-info.java` with `@ApplicationModule`. Inter-module public APIs in future phases will live either at the module root package or in explicitly annotated `@NamedInterface` packages (never exposing `adapter.out` or JPA entities). Because Phase 2 creates module seams without business classes yet, global ArchUnit rules on `..domain..` use `allowEmptyShould(true)` while dedicated negative fixture tests under `src/test/java` prove that both forbidden cross-module access (Spring Modulith) and prohibited domain-framework imports (ArchUnit) deterministically fail verification.

Alternative considered: start with microservices or a generic shared-domain package. Rejected because the approved Cloud scale (<=20 memberships/workspace, ~50–100 initial concurrent users, single region/instance) needs transactional simplicity, lower operating cost, and boundaries that can evolve without distributed-systems overhead.

### 2. Treat the approved dependency matrix as a gate, not a suggestion

The Phase 2 implementation must declare the target versions deliberately and run a compatibility probe before relying on them. The probe must demonstrate:
- Clean Java 17 Maven Wrapper build and JUnit 6 (`6.1.x` or Spring Boot 4.1.x BOM-managed JUnit 6) execution with AssertJ and Mockito.
- Spring Modulith 2.1.x boundary-test execution and ArchUnit domain-purity verification.
- PostgreSQL 18.x Testcontainers integration startup and Flyway (`flyway-core` + `flyway-database-postgresql`) compatibility verified using an ephemeral test-only migration fixture in `src/test/resources` (zero business migrations in `src/main`).
- Spring Boot 4.1.x serialization with Jackson 3 (`tools.jackson.*`) and `springdoc-openapi` (`3.0.3` or compatible `3.x` release) / Swagger UI startup in a non-production `compat` profile.
- `openapi-generator-maven-plugin` (>= `7.20.0`, `generatorName=spring`, `interfaceOnly=true`, `useSpringBoot4=true`, `openApiNullable=false`) consuming an isolated OpenAPI 3.1 sample fixture covering `UUID`, `DATE`, UTC `TIMESTAMPTZ`, enum, and JSON Schema 2020-12 nullable fields — generated into an isolated compatibility/test scope without publishing Phase 3 canonical schemas or polluting production module boundaries.

Spring Boot 4.0.5 may replace the 4.1.x target only after the probe has failed with recorded evidence. The focused fallback decision must document the failure, selected Spring Boot 4.0.5 version, any required coupled alignment for Spring Modulith and the JUnit BOM, affected components, and passing gate evidence before implementation continues. No version may silently drift in build files, generated artifacts, or CI.

Alternative considered: select convenient versions independently during each later phase or pin rigid patch numbers that fight Spring Boot's BOM. Rejected because contract generation, documentation, serialization, test engines, Flyway, and framework upgrades interact tightly and should be proven coherently once at the foundation.

### 3. Establish profiles, fail-fast secret validation, and deterministic local dependencies without committing secrets

Foundation configuration will define explicit environment profiles:
- `default` (`application.yml`): safe-by-default posture — Swagger UI disabled, Actuator restricted to minimal `health` (`show-details=never`, `show-components=never`, liveness/readiness probes enabled), structured logging with `correlationId`, and zero embedded credentials.
- `local` (`application-local.yml`): connects to local Docker Compose PostgreSQL using settings from process environment variables or an explicit Spring Boot properties import of the git-ignored `.env` file. The non-secret template is `.env.example`.
- `compat` / `test`: non-production verification profile used by Testcontainers, Flyway test probe, and the `springdoc-openapi`/Swagger UI compatibility probe.
- `prod` (`application-prod.yml`): requires validation of externalized secrets during early startup. `RequiredSecretsValidator` checks the bound `@ConfigurationProperties`, and a custom Spring Boot `FailureAnalyzer` reports only the property names of missing, blank, or placeholder secrets. Other profiles can opt in with `tagsflow.security.strict-secrets=true`.

Local Docker Compose (`backend/docker-compose.yml` or root-linked compose) will run deterministic pinned non-production images for PostgreSQL `18.x` (mounting its persistent volume at `/var/lib/postgresql` per the PostgreSQL 18 image layout, with a `pg_isready` healthcheck and an init script creating separate `tagsflow` and `keycloak` databases) and Keycloak `26.7.x` (minimum `26.7.5`, backed by the separate `keycloak` database so Keycloak tables never collide with TagsFlow Flyway migrations). Default local port mappings are PostgreSQL `5432` (configurable via `.env`), Keycloak `8180`, backend `8080`, and frontend Vite `5173`. Compose requires credentials from `.env` (no hardcoded passwords in YAML) and documents safe placeholders in `.env.example`.

Alternative considered: commit development credentials or share one PostgreSQL database between Keycloak and TagsFlow. Rejected because committed credentials contradict the Cloud credential boundary and shared databases risk schema/Flyway conflicts.

### 4. Lay quality, Surefire/Failsafe, and closed-by-default observability seams before business implementation

The foundation will configure Maven Surefire for fast no-Docker unit and architecture tests (`*Test.java`, executed by `./mvnw test`) and Maven Failsafe for PostgreSQL Testcontainers integration probes (`*IT.java`, executed by `./mvnw verify`). H2 is not a replacement for PostgreSQL behavior; WireMock is introduced only when an external HTTP adapter is implemented in later phases.

Actuator, Micrometer, structured JSON logging, and OpenTelemetry preparation will expose safe health, metric, and correlation seams without creating a public operational surface by default (no `env`, `beans`, `configprops`, `heapdump`, or unprotected `metrics` exposed publicly; sensitive headers, cookies, tokens, secrets, prompts, and provider responses strictly excluded/redacted). Swagger UI is enabled only in the non-production compatibility probe in Phase 2; its canonical API surface and security policy remain Phase 3/4 work.

Alternative considered: run Testcontainers inside every unit test or delay testing and observability until the first business API. Rejected because slow Docker startup hurts TDD cadence while delayed boundary/redaction checks make leakage more expensive to fix later.

### 5. Preserve a zero-data migration posture

This new backend has no production data, database schema, or released clients. Phase 2 therefore has no runtime data migration. Its rollback strategy is to revert the isolated foundation commit or remove/rework the unapproved compatibility branch before downstream capabilities are built. Once Flyway migrations and deployments exist, later changes must define database rollback and release gates explicitly.

Alternative considered: introduce generic business tables or a placeholder API to validate persistence. Rejected because it would pre-decide later domain and API contracts outside their focused phases.

## Risks / Trade-offs

- [Target versions are incompatible] → Run the documented probe before business implementation; use 4.0.5 only through the recorded fallback decision.
- [Module boundaries erode early] → Require Spring Modulith verification and keep cross-module dependencies visible in review.
- [Foundation leaks secrets through diagnostics] → Use safe defaults, redact configuration sources, and test public failure/logging behavior before adding provider integrations.
- [A generic bootstrap pre-decides business design] → Exclude business entities, endpoints, Flyway business migrations, and Keycloak flows from this change.
- [Local dependencies differ from production behavior] → Use PostgreSQL Testcontainers and deterministic Docker Compose settings, while deferring production sizing/vendor selection.

## Migration Plan

1. Create the isolated backend foundation branch and its OpenSpec artifacts.
2. Implement the compatibility probe and foundation only after this change is approved.
3. Record the target-version evidence or an approved documented Spring Boot fallback decision.
4. Allow Phase 3 and later focused changes to depend on the resulting baseline only after the probe succeeds.
5. If the foundation is rejected before downstream work, revert the isolated change; no business data, schema migration, or user-facing contract requires recovery.

## Open Questions

- Exact patch versions resolved by the Spring Boot 4.1.x BOM (`spring-boot`, `spring-modulith`, `junit`, `flyway`, `springdoc-openapi`, `openapi-generator-maven-plugin`) will be verified and recorded during Phase 2 compatibility-gate execution rather than changed silently.
- Keycloak realm/client identifiers, OIDC redirect URIs, and developer seed identities remain deferred until Phase 4 (`Identity, BFF, and session`).
