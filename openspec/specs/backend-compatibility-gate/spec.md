# backend-compatibility-gate Specification

## Purpose
Define the approved backend technology compatibility matrix, required cross-tool interoperability verification evidence, documented fallback controls, and scope boundaries for the TagsFlow AI backend foundation.

## Requirements

### Requirement: Approved backend compatibility matrix
Phase 2 SHALL verify the following approved target matrix before later backend capabilities depend on it:

#### Scenario: The target stack is selected
- **WHEN** the team selects concrete versions for the Phase 2 compatibility check
- **THEN** the target matrix SHALL include:
  - Java 17.
  - Spring Boot 4.1.x target.
  - Spring Modulith 2.1.x.
  - JUnit 6.1.x (or the JUnit 6 version managed by the Spring Boot 4.1.x BOM, recording the exact verified version).
  - PostgreSQL 18.x with Flyway PostgreSQL support (`flyway-database-postgresql`).
  - Keycloak 26.7.x (minimum `26.7.5` to include 26.7 security patches, pinned by exact image tag).
  - `springdoc-openapi` 3.0.3 or a compatible 3.x release for Spring Boot 4.1.x and Jackson 3.
  - `openapi-generator-maven-plugin` >= 7.20.0 configured for Spring Boot 4 / Jackson 3 (`useSpringBoot4=true`, `openApiNullable=false`).
  - OpenAPI 3.1.
- **THEN** Spring Boot 4.0.5 SHALL be the only permitted fallback for the Spring Boot target and SHALL be selected only after the compatibility gate records a 4.1.x failure; if invoked, the recorded fallback decision MAY also document coupled compatible minor/patch alignment for Spring Modulith and the JUnit 6 BOM. No approved version SHALL be silently changed, downgraded, or replaced without recorded evidence.

#### Scenario: Target matrix passes
- **WHEN** the compatibility gate succeeds with the approved target matrix
- **THEN** the recorded evidence identifies the concrete tested versions
- **THEN** later changes may depend on that documented baseline

#### Scenario: Target matrix fails
- **WHEN** the Spring Boot 4.1.x target fails a required compatibility check
- **THEN** the failure evidence identifies the failing component and reproducible condition
- **THEN** implementation does not substitute another version until a documented fallback decision is approved

### Requirement: Cross-tool compatibility evidence
The compatibility gate SHALL record execution evidence proving clean Java 17 builds, JUnit 6 tests, Spring Modulith/ArchUnit verification, PostgreSQL 18.x Testcontainers + Flyway compatibility, Spring Boot/Jackson 3 serialization, non-production `springdoc-openapi`/Swagger UI startup, and OpenAPI 3.1 consumption via `openapi-generator-maven-plugin` (>= 7.20.0).

#### Scenario: Compatibility evidence is captured
- **WHEN** the required compatibility checks run
- **THEN** The evidence SHALL include the command or automated check, result, tested versions, and relevant safe diagnostics. It SHALL NOT include secrets, tokens, cookies, authorization codes, raw provider content, or private environment values.

#### Scenario: Gate evidence is reviewed
- **WHEN** Phase 2 review evaluates the compatibility gate
- **THEN** it can trace each required interoperability check to a passing or failing result
- **THEN** the review does not rely only on dependency declarations without execution evidence

#### Scenario: Swagger compatibility probe runs
- **WHEN** the non-production compatibility probe starts the documentation stack
- **THEN** `springdoc-openapi` and Swagger UI start without exposing a public production documentation surface
- **THEN** the probe does not establish a canonical business API schema outside Phase 3

### Requirement: Documented fallback and change control
If a compatibility check fails, the backend foundation SHALL preserve the failing evidence and define the proposed remediation, affected future phases, and rollback implications. A Spring Boot 4.0.5 fallback SHALL be documented before it is adopted. Any other version change SHALL require an explicit update to the backend technical definition and the root Cloud MVP contract when the product or HTTP boundary is affected.

#### Scenario: Approved Spring Boot fallback is needed
- **WHEN** recorded evidence proves Spring Boot 4.1.x cannot satisfy the required gate
- **THEN** a focused decision records why 4.0.5 is selected, any coupled Spring Modulith or JUnit BOM version alignment required, and which checks pass with it
- **THEN** downstream implementation uses only the documented approved fallback

#### Scenario: Unapproved dependency change is proposed
- **WHEN** a change proposes a dependency version outside the approved matrix
- **THEN** review requires compatibility evidence and an explicit documented decision before adoption
- **THEN** the version is not introduced as an implicit build-file edit

### Requirement: Compatibility gate scope boundary
The compatibility gate SHALL validate framework/tool interoperability only. It SHALL NOT introduce canonical REST endpoint schemas, Problem Details behavior, business persistence models, Keycloak login/session behavior, workspace authorization, or provider integrations; those requirements remain owned by later focused phases.

#### Scenario: Gate implementation is reviewed for scope
- **WHEN** Phase 2 changes are reviewed
- **THEN** compatibility probe artifacts are limited to framework/tool verification and safe non-business fixtures
- **THEN** a proposal for a business endpoint, authentication flow, or production schema is deferred to its roadmap phase
