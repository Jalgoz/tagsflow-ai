## Context

The backend repository is new and contains only governance/OpenSpec setup. The approved Cloud MVP product contract lives in `Jalgoz/tagsflow-ai`; it requires a separate Java 17 Spring Boot modular monolith, PostgreSQL, Spring Modulith, contract-first OpenAPI, and strong security boundaries. Phase 2 must establish the technical base without pulling future identity, workspace, project, work-item, AI, migration, or deployment capabilities into one change.

The approved dependency matrix is intentionally constrained: Spring Boot 4.1.x is the target; Spring Boot 4.0.5 is the only fallback and only after documented compatibility failure; Spring Modulith 2.1.x; JUnit 6.1.2; PostgreSQL 18.x; Keycloak 26.7.x; `springdoc-openapi` 3.0.3 or a compatible patch release; and OpenAPI 3.1. The compatibility gate must prove that the selected combination works before downstream phases build on it.

## Goals / Non-Goals

**Goals:**

- Establish a reproducible backend bootstrap direction using Java 17, Maven Wrapper, Spring Boot, and a modular-monolith layout.
- Establish lightweight hexagonal boundaries inside `identity`, `workspace`, `project`, `workitem`, `catalog`, `insights`, `ai`, `migration`, `audit`, `shared`, and `configuration`.
- Make Spring Modulith boundary verification, JUnit 6.1.2, AssertJ, Mockito, and PostgreSQL Testcontainers part of the technical baseline.
- Define a compatibility-gate protocol with recorded build, test, serialization, generated-contract, and Swagger UI evidence.
- Establish safe configuration, secret-redaction, local dependency, observability, and rollback boundaries for later focused changes.

**Non-Goals:**

- Implementing real users, Keycloak login/session behavior, workspaces, invitations, projects, tasks, tags, AI operations, local-data migration, or business database tables.
- Publishing canonical endpoint schemas or functional REST endpoints; Phase 3 owns OpenAPI, Problem Details, and Swagger API contract work.
- Creating a production deployment, selecting a hosting vendor, assigning RPO/RTO values, or configuring production secrets.
- Replacing the frontend-owned Cloud product contract, altering frontend behavior, or introducing excluded Cloud MVP capabilities.

## Decisions

### 1. Begin with a modular monolith and explicit module seams

The backend will start as one Spring Boot deployment with named modules and lightweight hexagonal boundaries. The domain model sits at each module center; application use cases coordinate domain behavior; HTTP or scheduled entry points are inbound adapters; persistence, Keycloak, Groq, clock, and other integrations are outbound adapters. Spring Modulith verification will test declared module boundaries before business features accumulate.

`shared` is restricted to small cross-cutting primitives. It must not own business rules or become a dependency shortcut between modules. Domain code must not import Spring, JPA, Jackson, HTTP, Keycloak, Groq, or PostgreSQL types.

Alternative considered: start with microservices or a generic shared-domain package. Rejected because the approved Cloud scale and roadmap need transactional simplicity, lower operating cost, and boundaries that can evolve without distributed-systems overhead.

### 2. Treat the approved dependency matrix as a gate, not a suggestion

The Phase 2 implementation must declare the target versions deliberately and run a compatibility probe before relying on them. The probe must demonstrate a clean Java 17 build, JUnit 6.1.2 test execution, Spring Modulith boundary-test execution, PostgreSQL integration-test startup, Spring Boot serialization with Jackson 3, `springdoc-openapi`/Swagger UI startup, and OpenAPI Generator consumption of an OpenAPI 3.1 sample contract.

Spring Boot 4.0.5 may replace the 4.1.x target only after the probe has failed with recorded evidence. The failure, selected fallback, affected components, and any required adjustment must be documented in a focused decision before implementation continues. No version may silently drift in build files, generated artifacts, or CI.

Alternative considered: select convenient versions independently during each later phase. Rejected because contract generation, documentation, serialization, test engines, and framework upgrades can fail together and should be proven once at the foundation.

### 3. Establish configuration and local dependencies without committing secrets

Foundation configuration will be externalized by environment profiles and safe example files. Local Docker Compose will later provide PostgreSQL and Keycloak with deterministic, non-production configuration. Values such as database credentials, Keycloak client secrets, session settings, encryption master keys, and telemetry credentials must remain out of source control.

The base application configuration will fail safely when a required secret is absent and must never echo secret values in errors, logs, traces, health output, generated documentation, or test reports. Sensitive-data redaction is a cross-cutting baseline even before the corresponding business capabilities exist.

Alternative considered: commit development credentials to simplify first runs. Rejected because it establishes unsafe production-like habits and contradicts the Cloud credential boundary.

### 4. Lay quality and observability seams before business implementation

The foundation will include test layers that later capabilities can extend: isolated domain/application tests, Spring Modulith module-boundary tests, PostgreSQL Testcontainers integration tests, and WireMock only where an external HTTP adapter is introduced. H2 is not a replacement for PostgreSQL behavior.

Actuator, Micrometer, structured logging, and OpenTelemetry preparation will expose safe health, metric, and correlation seams without raw request bodies, tokens, secrets, prompts, or provider responses. Swagger UI is needed only as a compatibility probe in Phase 2; its endpoint policy and canonical API surface remain Phase 3 work.

Alternative considered: delay testing and observability until the first business API. Rejected because module leakage, database incompatibility, and sensitive logging become more expensive to correct after capabilities depend on them.

### 5. Preserve a zero-data migration posture

This new backend has no production data, database schema, or released clients. Phase 2 therefore has no runtime data migration. Its rollback strategy is to revert the isolated foundation commit or remove/rework the unapproved compatibility branch before downstream capabilities are built. Once Flyway migrations and deployments exist, later changes must define database rollback and release gates explicitly.

Alternative considered: introduce generic business tables or a placeholder API to validate persistence. Rejected because it would pre-decide later domain and API contracts outside their focused phases.

## Risks / Trade-offs

- [Target versions are incompatible] → Run the documented probe before business implementation; use 4.0.5 only through the recorded fallback decision.
- [Module boundaries erode early] → Require Spring Modulith verification and keep cross-module dependencies visible in review.
- [Foundation leaks secrets through diagnostics] → Use safe defaults, redact configuration sources, and test public failure/logging behavior before adding provider integrations.
- [A generic bootstrap pre-decides business design] → Exclude business entities, endpoints, Flyway business migrations, and Keycloak flows from this change.
- [Local dependencies differ from production behavior] → Use PostgreSQL Testcontainers and deterministic Docker Compose settings, while deferring production sizing/vendor selection.
- [No remote push is available through local SSH] → Keep local commits reviewable; publish only after the machine has a GitHub-authorized SSH key or another approved authenticated push path.

## Migration Plan

1. Create the isolated backend foundation branch and its OpenSpec artifacts.
2. Implement the compatibility probe and foundation only after this change is approved.
3. Record the target-version evidence or an approved documented Spring Boot fallback decision.
4. Allow Phase 3 and later focused changes to depend on the resulting baseline only after the probe succeeds.
5. If the foundation is rejected before downstream work, revert the isolated change; no business data, schema migration, or user-facing contract requires recovery.

## Open Questions

- What exact Maven coordinates and patch versions satisfy the compatibility gate remains an implementation-time verification, not an invitation to change the approved matrix silently.
- The initial package/module dependency declarations and test class naming can be selected during implementation provided they preserve the specified module and hexagonal boundaries.
- Exact local Docker Compose port mappings, Keycloak realm/client identifiers, and developer seed identities remain deferred until a focused identity/local-environment change needs them.
