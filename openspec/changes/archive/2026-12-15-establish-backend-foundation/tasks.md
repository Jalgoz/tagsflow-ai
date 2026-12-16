## 1. Reproducible backend bootstrap

- [x] 1.1 Create the Java 17 Maven Wrapper project baseline (`com.tagsflow:tagsflow-backend`, root package `com.tagsflow.backend`) with Surefire (`*Test`) / Failsafe (`*IT`) separation and declare the approved target dependency matrix without selecting an undocumented fallback.
- [x] 1.2 Create the Spring Boot modular-monolith bootstrap and the 11 named module seams (`package-info.java` with `@ApplicationModule`): 9 hexagonal business modules (`identity`, `workspace`, `project`, `workitem`, `catalog`, `insights`, `ai`, `migration`, `audit`) plus `shared` (`OPEN`) and `configuration`, without business entities, endpoints, or Flyway business migrations.
- [x] 1.3 Add Spring Modulith module-boundary verification and ArchUnit domain-purity tests (using `allowEmptyShould(true)` for empty Phase 2 business packages) plus dedicated negative test fixtures proving forbidden cross-module access and forbidden domain-framework imports fail verification.
- [x] 1.4 Add safe profile/configuration structure (`default`, `local`, `compat`/`test`, `prod`), `.env.example` non-secret placeholders, ignored `.env` rules, and early secret validation through `RequiredSecretsValidator`, `@ConfigurationProperties`, and a safe `FailureAnalyzer`. Test mandatory validation in `prod` and opt-in strict validation in other profiles.

## 2. Compatibility gate implementation

- [x] 2.1 Implement a repeatable compatibility-gate test/verification suite that reports tested concrete versions and safe outcomes for Java 17, Spring Boot, Spring Modulith, JUnit 6, PostgreSQL 18 + Flyway, Keycloak 26.7.x, `springdoc-openapi`, `openapi-generator-maven-plugin`, Jackson 3, and OpenAPI 3.1.
- [x] 2.2 Verify clean Java 17 Maven Wrapper build execution (`./mvnw test` and `./mvnw verify`), JUnit 6 (`6.1.x` or Boot 4.1.x BOM-managed JUnit 6) execution, AssertJ/Mockito test support, and Spring Modulith + ArchUnit boundary-test execution.
- [x] 2.3 Add an isolated non-canonical OpenAPI 3.1 sample fixture (covering `UUID`, `DATE`, UTC `TIMESTAMPTZ`, enum, and JSON Schema 2020-12 nullable fields) and verify `openapi-generator-maven-plugin` (>= `7.20.0`, `useSpringBoot4=true`, `openApiNullable=false`) compiles cleanly with Jackson 3 without defining Phase 3 canonical schemas or polluting `src/main` modules.
- [x] 2.4 Verify Spring Boot/Jackson 3 serialization and `springdoc-openapi` (`3.0.3` or compatible `3.x`) / Swagger UI startup in a non-production `compat` profile without publishing a production documentation surface.
- [x] 2.5 Record target-matrix evidence or, only after a reproducible Spring Boot 4.1.x failure, create the focused documented decision needed to use Spring Boot 4.0.5 (including any coupled Spring Modulith / JUnit BOM alignment).

## 3. PostgreSQL, local dependencies, and quality seams

- [x] 3.1 Add PostgreSQL 18.x Testcontainers support (`*IT.java` via Failsafe) with a non-business persistence/Flyway (`flyway-database-postgresql`) compatibility probe using an ephemeral test-only migration fixture; verify no H2 substitute is used.
- [x] 3.2 Add deterministic Docker Compose services for PostgreSQL 18.x (volume at `/var/lib/postgresql`, `pg_isready` healthcheck, init script creating separate `tagsflow` and `keycloak` databases) and Keycloak 26.7.x (minimum `26.7.5`, backed by the `keycloak` DB) using only `.env` variables and `.env.example` non-secret placeholders.
- [x] 3.3 Document local startup, ports, test prerequisites (`./mvnw test` vs `./mvnw verify`), teardown, and no-paid-license expectations without selecting a production hosting vendor.
- [x] 3.4 Add the closed-by-default Actuator (`health` only with `show-details=never`, probes enabled), Micrometer, structured JSON logging with `correlationId`, and OpenTelemetry-preparation baseline with tests that reject secret/raw-content leakage from diagnostics.

## 4. Scope and release review

- [x] 4.1 Review the implementation against `backend-foundation` and `backend-compatibility-gate` requirements; verify it adds no identity flow, business API, business schema, authorization implementation, or provider integration.
- [x] 4.2 Run Maven build, focused unit/module/integration probes, compatibility-gate checks, and OpenSpec validation; record safe evidence and any approved fallback decision.
- [x] 4.3 Review the final diff for secrets, generated build output, undocumented dependency drift, and scope leakage; document the rollback as a revertable foundation-only change.
