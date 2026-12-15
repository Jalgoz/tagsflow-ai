# Backend Phase 2 Compatibility-Gate Evidence

## Decision Summary

- **Change** `establish-backend-foundation` (Phase 2, Backend Modular-Monolith Foundation & Compatibility Gate)
- **Outcome** Independent QA passed the compatibility checks on Windows on 2026-12-15. The working tree was based on commit `597a82d` and included the final local remediation changes.
- **Spring Boot decision** The gate passed on the approved `4.1.x` target with `4.1.3`. The documented fallback is `4.0.5` if the target fails.

## Verified Concrete Dependency & Runtime Matrix

| Component | Approved target | Observed concrete version | Verification source |
| --- | --- | --- | --- |
| Java runtime | Java 17 | Eclipse Temurin `17.0.17+10` | `java -version`, `CompatibilityMatrixEvidenceTest`, `ToolchainBaselineTest` |
| Spring Boot | `4.1.x` | `4.1.3` | `CompatibilityMatrixEvidenceTest`, dependency tree |
| Spring Modulith | `2.1.x` | `2.1.3` | `ModulithArchitectureTest`, dependency tree |
| JUnit Jupiter | `6.1.x` or Spring Boot `4.1.x` BOM-managed JUnit 6 | `6.0.3` | `CompatibilityMatrixEvidenceTest`, dependency tree |
| AssertJ | AssertJ | `3.27.7` | Dependency tree, test suites |
| Mockito | Mockito | `5.23.0` | Dependency tree, unit test suite |
| Jackson Databind | Jackson 3 (`tools.jackson`) | `3.1.8` | `OpenApi31Jackson3CompatTest`, dependency tree |
| Hibernate ORM | Spring Boot BOM | `7.4.15.Final` | `Postgres18FlywayCompatIT`, dependency tree |
| PostgreSQL server | `18.x` | `18.3` (`postgres:18.3-alpine`) | `Postgres18FlywayCompatIT`, original Compose smoke test |
| PostgreSQL JDBC driver | Spring Boot BOM | `42.7.14` | `CompatibilityMatrixEvidenceTest`, dependency tree |
| Flyway | `flyway-database-postgresql` | `12.4.0` | `Postgres18FlywayCompatIT`, dependency tree |
| Keycloak | `26.7.x` (at least `26.7.5`) | `26.7.5` (`quay.io/keycloak/keycloak:26.7.5`) | Compose definition, original Compose smoke test |
| `springdoc-openapi` | `3.0.3` or compatible `3.x`, exposed in the `compat` profile | `3.3.0` (`springdoc-openapi-starter-webmvc-ui`) | `SwaggerCompatProfileTest`, dependency tree |
| OpenAPI Generator | At least `7.20.0`, with `useSpringBoot4=true` and `openApiNullable=false` | `7.28.0` | Maven code generation, `OpenApi31Jackson3CompatTest` |
| OpenAPI specification | `3.1` probe fixture | `3.1.0` | `src/test/resources/compat/openapi-3.1-probe.yaml`, `SwaggerCompatProfileTest` |
| Testcontainers | PostgreSQL | `2.0.5` | `Postgres18FlywayCompatIT`, dependency tree |
| H2 (`com.h2database`) | Forbidden | 0 resolved artifacts | Dependency tree, `CompatibilityMatrixEvidenceTest` |

## Verification Commands & Outcomes

### 1. Initial remediation checkpoint

| Command | Directory | Observed result |
| --- | --- | --- |
| `node scripts/harness/check-gates.mjs --run-id premerge-foundation-remediation-20261215` | Repository root | Exit 0, all four selected gates passed. |
| `openspec validate --all --strict` | Repository root | Ran in the integrated gate. All 25 items passed. |
| `node scripts/harness/check-secrets.mjs` | Repository root | Ran in the integrated gate. Passed after scanning 607 files. |
| `node scripts/harness/validate-harness.mjs` | Repository root | Ran in the integrated gate and passed. |
| `.\mvnw.cmd --batch-mode verify` | `backend/` | Ran in the integrated gate through native Windows `cmd.exe`. Surefire ran 57 tests and Failsafe ran 1. Both reported zero failures, errors, or skips. Maven reported `BUILD SUCCESS`. |
| `node --test scripts/harness/harness-regressions.test.mjs` | Repository root | All 7 tests passed on Windows. |
| `.\mvnw.cmd --batch-mode dependency:tree` | `backend/` | Exit 0. No `com.h2database` dependency in the resolved tree. |

A separate Maven `verify` in a clean archive of the unmodified base commit `597a82d` passed with 52 Surefire tests and 1 Failsafe test.

### 2. Final remediation checkpoint

Independent QA ran `node scripts/harness/check-gates.mjs --run-id premerge-foundation-qa-20261215` from the repository root. All four gates passed, including OpenSpec strict validation (25 of 25), secret scanning, and harness validation. Native Windows Maven verification took 73.4 seconds and reported `BUILD SUCCESS`. Surefire ran 60 tests and Failsafe ran 1 PostgreSQL 18.3 and Flyway integration test. Both suites reported zero failures, errors, or skips. The Maven output is recorded in the ignored local log `.harness/runs/premerge-foundation-qa-20261215/logs/backend-verify.log`.

Independent QA also passed all 7 harness regression tests, static Compose validation, and both shell-script line-ending checks. The final `StructuredLoggingRedactionTest` suite passed all 20 tests in the targeted implementation run and the independent Maven run.

### 3. Maven compatibility probes

- Spring Modulith and ArchUnit verified the 11 named modules, including cycle, cross-module internal access, and domain purity rules.
- The Maven run generated the OpenAPI 3.1 fixture into test scope, produced Jakarta types without `JsonNullable`, and exercised Jackson 3 round-trips for UUID, date, UTC offset, enum, and explicit null.
- The `compat` profile served Swagger UI and OpenAPI 3.1 documents. The tests verified that documentation remains disabled by default and in `prod` and that Actuator exposes health with details suppressed.
- `Postgres18FlywayCompatIT` applied a test-only Flyway migration in a PostgreSQL 18.3 container, verified transaction rollback, and checked that the main Flyway migration directory has no SQL business migrations.
- `SecretFailFastStartupTest` ran 12 tests. It covers early validation of bound `@ConfigurationProperties` by `RequiredSecretsValidator`, mandatory validation in `prod`, opt-in validation in other profiles, and a `FailureAnalyzer` that reports invalid property names without values.
- `StructuredLoggingRedactionTest` covered sensitive data redaction and correlation IDs. It ran 17 tests at the initial checkpoint and 20 at the final checkpoint.

### 4. Local Docker Compose static and live verification

On 2026-12-15, `docker compose --env-file .env.example config --quiet` returned exit 0 from `backend/`. The rerun also confirmed LF line endings in `backend/mvnw` and `backend/docker/postgres/init-databases.sh`.

The original foundation report recorded a separate live Compose smoke using `docker compose --env-file .env.example up -d`. In that earlier run:

- `postgres:18.3-alpine` used the volume mount at `/var/lib/postgresql`, and its `pg_isready` healthcheck reached healthy status.
- `quay.io/keycloak/keycloak:26.7.5` returned HTTP 200 from `http://localhost:8180/realms/master`.
- `psql` reported PostgreSQL `18.3` and confirmed the separate `tagsflow` and `keycloak` databases. It found zero tables in `tagsflow` and 100 Keycloak tables in `keycloak`.
- `docker compose --env-file .env.example down -v` removed both test containers, the volume, and the Compose network.

### 5. Local Spring profile smoke on the remediation working tree

The documented Git Bash and PowerShell commands ran on Windows with disposable PostgreSQL 18.3 containers and temporary local settings outside the working tree. Both launches used the `local` profile and the explicit `.env` properties import. In both runs, `/actuator/health` returned HTTP 200 and status `UP` with liveness and readiness groups.

```bash
./mvnw '-Dspring-boot.run.profiles=local' '-Dspring-boot.run.arguments=--spring.config.import=file:./.env[.properties]' spring-boot:run
```

```powershell
.\mvnw.cmd '-Dspring-boot.run.profiles=local' '-Dspring-boot.run.arguments=--spring.config.import=file:./.env[.properties]' spring-boot:run
```

## Scope & Rollback Posture

Phase 2 adds the backend foundation and compatibility test fixtures. Its verification covers the absence of business endpoints, entities, and migrations. The foundation can be rolled back with a Git revert before downstream phases introduce business migrations or production data.
