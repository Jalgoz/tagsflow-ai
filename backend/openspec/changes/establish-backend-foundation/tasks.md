## 1. Reproducible backend bootstrap

- [ ] 1.1 Create the Java 17 Maven Wrapper project baseline and declare the approved target dependency matrix without selecting an undocumented fallback.
- [ ] 1.2 Create the Spring Boot modular-monolith bootstrap and named module seams with lightweight hexagonal package boundaries, without business entities, endpoints, or Flyway business migrations.
- [ ] 1.3 Add Spring Modulith module-boundary declarations and a failing-rule test that proves forbidden module access is detected.
- [ ] 1.4 Add safe profile/configuration structure, non-secret examples, ignored local environment files, and safe missing-secret failure behavior.

## 2. Compatibility gate implementation

- [ ] 2.1 Implement a repeatable compatibility-gate command or test suite that reports tested versions and safe outcomes for Java, Spring Boot, Spring Modulith, JUnit, PostgreSQL, Keycloak, `springdoc-openapi`, and OpenAPI.
- [ ] 2.2 Verify clean Java 17 build execution, JUnit 6.1.2 execution, AssertJ/Mockito test support, and Spring Modulith boundary-test execution.
- [ ] 2.3 Add a non-canonical OpenAPI 3.1 sample fixture and verify OpenAPI Generator can consume it without defining Phase 3 endpoint schemas.
- [ ] 2.4 Verify Spring Boot/Jackson 3 serialization and `springdoc-openapi`/Swagger UI startup in a non-production compatibility profile without publishing a production documentation surface.
- [ ] 2.5 Record target-matrix evidence or, only after a reproducible Spring Boot 4.1.x failure, create the focused documented decision needed to use Spring Boot 4.0.5.

## 3. PostgreSQL, local dependencies, and quality seams

- [ ] 3.1 Add PostgreSQL Testcontainers support and one non-business integration probe; verify no H2 substitute is used.
- [ ] 3.2 Add deterministic Docker Compose services for PostgreSQL 18.x and Keycloak 26.7.x using only non-production configuration and no committed credentials.
- [ ] 3.3 Document local startup, test prerequisites, teardown, and no-paid-license expectations without selecting a production hosting vendor.
- [ ] 3.4 Add the safe Actuator, Micrometer, structured-logging, and OpenTelemetry-preparation baseline with tests that reject secret/raw-content leakage from diagnostics.

## 4. Scope and release review

- [ ] 4.1 Review the implementation against `backend-foundation` and `backend-compatibility-gate` requirements; verify it adds no identity flow, business API, business schema, authorization implementation, or provider integration.
- [ ] 4.2 Run Maven build, focused unit/module/integration probes, compatibility-gate checks, and OpenSpec validation; record safe evidence and any approved fallback decision.
- [ ] 4.3 Review the final diff for secrets, generated build output, undocumented dependency drift, and scope leakage; document the rollback as a revertable foundation-only change.
