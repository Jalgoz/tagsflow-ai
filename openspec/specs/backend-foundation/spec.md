# backend-foundation Specification

## Purpose
Define the reproducible Spring Boot modular-monolith bootstrap, hexagonal module boundaries, safe externalized configuration, local Docker Compose dependencies, and zero-leak observability baseline under `backend/`.

## Requirements

### Requirement: Reproducible modular backend foundation
The backend foundation SHALL target Java 17 under `backend/` (`com.tagsflow:tagsflow-backend`, root package `com.tagsflow.backend`) with Maven Wrapper separating Surefire (`*Test`) and Failsafe (`*IT`). It SHALL establish a Spring Boot modular monolith with 9 hexagonal business modules (`identity`, `workspace`, `project`, `workitem`, `catalog`, `insights`, `ai`, `migration`, `audit`) plus `shared` (`OPEN`) and `configuration`.

#### Scenario: A module defines its boundaries
- **WHEN** a business module is established
- **THEN** Each of the 9 business modules SHALL preserve lightweight hexagonal boundaries between `domain`, `application`, `adapter.in`, and `adapter.out`. The `domain` package SHALL NOT depend on Spring, JPA, Jackson, HTTP, Keycloak, Groq, or PostgreSQL. `shared` SHALL be declared as an `OPEN` module containing only genuine cross-cutting primitives and SHALL NOT become a container for business rules. `configuration` SHALL hold cross-cutting infrastructure wiring without business domain rules.

#### Scenario: Module boundary verification runs
- **WHEN** the backend foundation verification suite runs
- **THEN** Spring Modulith verifies the declared module boundaries and ArchUnit verifies intra-module domain purity
- **THEN** dedicated negative verification fixtures prove that forbidden cross-module access and prohibited domain-framework dependencies fail verification

#### Scenario: Foundation contains no premature business capability
- **WHEN** Phase 2 foundation artifacts are reviewed
- **THEN** they do not define functional business endpoints, business entities, or business Flyway migrations
- **THEN** later phases retain ownership of identity, workspace, project, work-item, catalog, AI, and migration behavior

### Requirement: Safe externalized configuration baseline
The backend foundation SHALL externalize environment-specific configuration and SHALL provide only non-secret example/configuration metadata in source control. Database credentials, Keycloak client secrets, session secrets, encryption master keys, and telemetry credentials SHALL NOT be committed.

The foundation SHALL fail safely when a required secret is absent and SHALL NOT expose secret values in public errors, logs, traces, health output, generated documentation, or test reports.

#### Scenario: Required secret is absent
- **WHEN** a profile requiring a secret starts without that value
- **THEN** startup or the affected capability fails with a safe diagnostic
- **THEN** the diagnostic does not reveal the missing value or another secret

#### Scenario: Configuration is reviewed
- **WHEN** source-controlled configuration and examples are inspected
- **THEN** they contain placeholders or environment variable references rather than usable production credentials
- **THEN** ignored local environment files remain outside the commit

### Requirement: Local dependency and quality baseline
The foundation SHALL provide deterministic local Docker Compose services for PostgreSQL 18.x and Keycloak 26.7.x (>= `26.7.5`) using only `.env` variables and `.env.example` placeholders. It SHALL establish JUnit 6, AssertJ, Mockito, Spring Modulith + ArchUnit boundary tests, Flyway PostgreSQL compatibility probing, and PostgreSQL Testcontainers (`*IT.java` via Failsafe) as the backend quality baseline.

#### Scenario: A test environment is selected
- **WHEN** the team adds a persistence test or simulates an external HTTP adapter
- **THEN** Persistence and transaction integration tests SHALL use PostgreSQL Testcontainers rather than H2. WireMock SHALL be used only where a later capability introduces an external HTTP adapter that needs deterministic simulation.

#### Scenario: Persistence test is added
- **WHEN** a backend persistence or transaction test is implemented
- **THEN** it targets PostgreSQL through Testcontainers or an equivalent PostgreSQL integration environment
- **THEN** H2 is not used as the compatibility substitute

#### Scenario: Developer prepares local dependencies
- **WHEN** a developer follows the approved local environment documentation
- **THEN** PostgreSQL 18.x (mounting persistent data at `/var/lib/postgresql` with `pg_isready` healthcheck and separate `tagsflow` and `keycloak` databases) and Keycloak 26.7.x (>= `26.7.5`, backed by the `keycloak` database) start deterministically
- **THEN** no committed production secret or paid local development license is required

### Requirement: Safe observability foundation
The backend foundation SHALL prepare Actuator (closed by default to minimal `health` with `show-details=never`, `show-components=never`, and probes enabled), Micrometer, structured JSON logging, and OpenTelemetry correlation without creating a public operational surface by default. Diagnostics, metrics, traces, and logs SHALL exclude credentials, cookies, tokens, authorization codes, raw prompts, raw responses, and provider secret material.

#### Scenario: A correlation-aware diagnostic is emitted
- **WHEN** the foundation records an operational event or a safe error diagnostic
- **THEN** it can include approved correlation metadata and outcome category
- **THEN** it excludes request secrets and raw content
