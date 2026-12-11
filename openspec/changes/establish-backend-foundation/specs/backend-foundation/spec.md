## ADDED Requirements

### Requirement: Reproducible modular backend foundation
The backend foundation SHALL target Java 17 and SHALL provide a Maven Wrapper-based build path. It SHALL establish a Spring Boot modular monolith with the initial module seams `identity`, `workspace`, `project`, `workitem`, `catalog`, `insights`, `ai`, `migration`, `audit`, `shared`, and `configuration`.

#### Scenario: A module defines its boundaries
- **WHEN** a business module is established
- **THEN** Each business module SHALL preserve lightweight hexagonal boundaries between domain, application, inbound adapters, and outbound adapters. The domain SHALL NOT depend on Spring, JPA, Jackson, HTTP, Keycloak, Groq, or PostgreSQL. `shared` SHALL contain only genuine cross-cutting primitives and SHALL NOT become a container for business rules.

#### Scenario: Module boundary verification runs
- **WHEN** the backend foundation verification suite runs
- **THEN** Spring Modulith verifies the declared module boundaries
- **THEN** a forbidden module dependency or prohibited domain-framework dependency fails verification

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
The foundation SHALL define the future local-dependency posture using Docker Compose for PostgreSQL 18.x and Keycloak 26.7.x with deterministic non-production configuration. It SHALL establish JUnit 6.1.2, AssertJ, Mockito, Spring Modulith boundary tests, and PostgreSQL Testcontainers as the backend quality baseline.

#### Scenario: A test environment is selected
- **WHEN** the team adds a persistence test or simulates an external HTTP adapter
- **THEN** Persistence and transaction integration tests SHALL use PostgreSQL Testcontainers rather than H2. WireMock SHALL be used only where a later capability introduces an external HTTP adapter that needs deterministic simulation.

#### Scenario: Persistence test is added
- **WHEN** a backend persistence or transaction test is implemented
- **THEN** it targets PostgreSQL through Testcontainers or an equivalent PostgreSQL integration environment
- **THEN** H2 is not used as the compatibility substitute

#### Scenario: Developer prepares local dependencies
- **WHEN** a developer follows the approved local environment documentation
- **THEN** PostgreSQL and Keycloak can be started with deterministic non-production configuration
- **THEN** no committed production secret or paid local development license is required

### Requirement: Safe observability foundation
The backend foundation SHALL prepare Actuator, Micrometer, structured logging, and OpenTelemetry correlation without creating a public operational surface by default. Diagnostics, metrics, traces, and logs SHALL exclude credentials, cookies, tokens, authorization codes, raw prompts, raw responses, and provider secret material.

#### Scenario: A correlation-aware diagnostic is emitted
- **WHEN** the foundation records an operational event or a safe error diagnostic
- **THEN** it can include approved correlation metadata and outcome category
- **THEN** it excludes request secrets and raw content
