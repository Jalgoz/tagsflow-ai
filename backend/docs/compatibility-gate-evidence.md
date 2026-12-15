# Backend Phase 2 Compatibility-Gate Evidence

## Decision Summary

- **Change:** `establish-backend-foundation` (Phase 2 — Backend Modular-Monolith Foundation & Compatibility Gate)
- **Outcome:** **PASS — Approved Target Matrix Verified (`Spring Boot 4.1.3`)**
- **Fallback Status:** **No fallback to Spring Boot `4.0.5` was required.** Every compatibility check (Java 17, Spring Boot `4.1.3`, Spring Modulith `2.1.3`, JUnit 6 via Boot BOM, Jackson 3, OpenAPI 3.1 code generation, `springdoc-openapi` in non-production `compat` profile, PostgreSQL `18.3` Testcontainers + Flyway, and Docker Compose PostgreSQL `18.3` + Keycloak `26.7.5`) passed reproducibly on the first verified run.
- **Safety Posture:** This report contains zero secrets, credentials, tokens, or `.env` values. No `.env` file was created or committed.

---

## Verified Concrete Dependency & Runtime Matrix

| Component | Approved Target | Observed Concrete Version | Verification Source |
| :--- | :--- | :--- | :--- |
| Java Runtime | Java 17 | `17.0.17+10` | `CompatibilityMatrixEvidenceTest`, `ToolchainBaselineTest` |
| Spring Boot | `4.1.x` (no silent fallback) | `4.1.3` | `pom.xml`, `CompatibilityMatrixEvidenceTest`, `dependency:tree` |
| Spring Modulith | `2.1.x` | `2.1.3` | `pom.xml`, `ModulithArchitectureTest`, `CompatibilityMatrixEvidenceTest` |
| JUnit Jupiter | JUnit 6 (Boot 4.1.x BOM-managed) | `6.0.3` | `CompatibilityMatrixEvidenceTest`, `dependency:tree` |
| AssertJ | AssertJ | `3.27.7` | `dependency:tree`, unit & integration test suites |
| Mockito | Mockito | `5.23.0` | `dependency:tree`, unit test suite |
| Jackson | Jackson 3 (`tools.jackson.*`) | `3.1.8` | `OpenApi31Jackson3CompatTest`, `CompatibilityMatrixEvidenceTest` |
| Hibernate ORM | Spring Boot 4.1.3 managed | `7.4.15.Final` | `Postgres18FlywayCompatIT`, `dependency:tree` |
| PostgreSQL Server | PostgreSQL `18.x` | `18.3` (`postgres:18.3-alpine`) | `Postgres18FlywayCompatIT`, Docker Compose live smoke test |
| PostgreSQL JDBC Driver | Spring Boot 4.1.3 managed | `42.7.14` | `CompatibilityMatrixEvidenceTest`, `dependency:tree` |
| Flyway | `flyway-database-postgresql` | `12.4.0` | `Postgres18FlywayCompatIT`, `dependency:tree` |
| Keycloak | `26.7.x` (`>= 26.7.5`) | `26.7.5` (`quay.io/keycloak/keycloak:26.7.5`) | `CompatibilityMatrixEvidenceTest`, Docker Compose live smoke test |
| `springdoc-openapi` | `3.x` (`compat` profile only) | `3.3.0` (`springdoc-openapi-starter-webmvc-ui`) | `SwaggerCompatProfileTest`, `CompatibilityMatrixEvidenceTest` |
| `openapi-generator-maven-plugin` | `>= 7.20.0` (`useSpringBoot4=true`, `openApiNullable=false`) | `7.28.0` | `pom.xml`, `OpenApi31Jackson3CompatTest` |
| OpenAPI Specification | `3.1` (non-canonical probe fixture) | `3.1.0` | `src/test/resources/compat/openapi-3.1-probe.yaml`, `SwaggerCompatProfileTest` |
| Testcontainers | PostgreSQL Testcontainers (zero H2) | `2.0.5` (`spring-boot-testcontainers:4.1.3`) | `Postgres18FlywayCompatIT`, `dependency:tree` |
| H2 (`com.h2database`) | **Forbidden** | **None (`0` matches)** | `dependency:tree`, `CompatibilityMatrixEvidenceTest` |

---

## Verification Commands & Outcomes

All commands below were executed against `backend/` (and repository root for secret scanning) with zero failures and zero errors.

### 1. Fast Unit & Architecture Suite (Surefire — No Docker Required)

- **Command (Windows PowerShell from `backend/`):**
  ```powershell
  .\mvnw.cmd --batch-mode test
  ```
- **Exit Code:** `0` (`BUILD SUCCESS`)
- **Result:** `37` tests run, `0` failures, `0` errors, `0` skipped.
- **Surefire / Failsafe Separation Confirmed:** `*IT.java` (`Postgres18FlywayCompatIT`) did **not** run during `test`.
- **Covered Suites:**
  - `CompatibilityMatrixEvidenceTest` (1) — verified exact target versions and logged safe matrix.
  - `DomainPurityNegativeTest` (10) — positive + negative ArchUnit domain purity checks.
  - `ModulithArchitectureTest` (5) — 11 named modules verified (`shared` OPEN, zero cycles, zero business entities/controllers/migrations).
  - `ModulithBoundaryNegativeTest` (1) — negative fixture proving forbidden cross-module internal access fails verification.
  - `ObservabilitySecurityTest` (6) — `/actuator/health` closed-by-default (`show-details=never`, probes enabled), Swagger/api-docs disabled by default & in `prod`.
  - `OpenApi31Jackson3CompatTest` (2) — generated `CompatSampleDto` & `InternalCompatProbeApi` use `jakarta.*`, zero `javax.*`, zero `JsonNullable`, zero leakage into `src/main`, and Jackson 3 round-trips `UUID`, `LocalDate`, UTC `OffsetDateTime`, enum, and explicit `null` for OpenAPI 3.1 nullable fields.
  - `SecretFailFastStartupTest` (5) — `prod` strict secret fail-fast via `@Validated @ConfigurationProperties` + `FailureAnalyzer` without echoing secret values.
  - `StructuredLoggingRedactionTest` (4) — JSON logs with `correlationId` and sensitive-value redaction.
  - `SwaggerCompatProfileTest` (2) — `/v3/api-docs` returns OpenAPI `3.1.x` with zero `/api/v1` paths and `/swagger-ui/index.html` returns HTTP `200` in `compat` profile only.
  - `ToolchainBaselineTest` (1) — Java 17 & baseline verification.

### 2. Full Verification Suite (Surefire + OpenAPI 3.1 Codegen + Failsafe PostgreSQL 18 Testcontainers)

- **Command A (Windows PowerShell from `backend/`):**
  ```powershell
  .\mvnw.cmd --batch-mode verify
  ```
  - **Exit Code:** `0` (`BUILD SUCCESS`)
  - **Surefire (`*Test`):** `37` run, `0` failures, `0` errors, `0` skipped.
  - **Failsafe (`*IT`):** `1` run (`Postgres18FlywayCompatIT`), `0` failures, `0` errors, `0` skipped.
- **Command B (Git Bash on Windows from `backend/`):**
  ```powershell
  & "C:\Program Files\Git\bin\bash.exe" ./mvnw --batch-mode verify
  ```
  - **Exit Code:** `0` (`BUILD SUCCESS`)
  - **Surefire (`*Test`):** `37` run, `0` failures, `0` errors, `0` skipped.
  - **Failsafe (`*IT`):** `1` run (`Postgres18FlywayCompatIT`), `0` failures, `0` errors, `0` skipped.
- **`Postgres18FlywayCompatIT` Verified Behaviors:**
  - Booted `postgres:18.3-alpine` via Testcontainers `2.0.5` and `@ServiceConnection`.
  - Confirmed PostgreSQL server major version `18` (`18.3`).
  - Applied test-only migration `classpath:db/compat-migration/V1__compat_probe.sql` via Flyway `12.4.0` (`flyway-database-postgresql`).
  - Verified transactional insert and rollback isolation via `TransactionTemplate`.
  - Confirmed `src/main/resources/db/migration` contains zero `.sql` business migrations.

### 3. Dependency Tree Audit (Zero H2 Verification)

- **Command (from `backend/`):**
  ```powershell
  .\mvnw.cmd --batch-mode dependency:tree
  ```
- **Exit Code:** `0`
- **H2 Check:** `0` matches for `h2database` / `com.h2database` across all scopes (`compile`, `runtime`, `test`).

### 4. Local Docker Compose Static & Live Smoke Verification

- **Line-Ending Check:** Confirmed LF-only (`hasCR=False`) for `backend/docker/postgres/init-databases.sh` and `backend/mvnw`.
- **Static Config Validation (from `backend/`):**
  ```powershell
  docker compose --env-file .env.example config --quiet
  ```
  - **Exit Code:** `0`
- **Live Stack Smoke Test (using `--env-file .env.example`, zero `.env` created):**
  - `docker compose --env-file .env.example up -d` — started `postgres` (`postgres:18.3-alpine`, volume at `/var/lib/postgresql`) and `keycloak` (`quay.io/keycloak/keycloak:26.7.5`).
  - PostgreSQL healthcheck (`pg_isready`) reached `healthy` status.
  - Keycloak responded with HTTP `200` on `http://localhost:8180/realms/master`.
  - `psql` verification inside `postgres`:
    - Server version: `PostgreSQL 18.3 on x86_64-pc-linux-musl`.
    - `\l` confirmed separate `tagsflow` and `keycloak` databases created by `init-databases.sh`.
    - `\dt` on `tagsflow` confirmed `0` tables (clean application database, zero business schema leakage).
    - `information_schema.tables` on `keycloak` confirmed `100` Keycloak tables initialized exclusively in the `keycloak` database.
- **Clean Teardown:**
  ```powershell
  docker compose --env-file .env.example down -v
  ```
  - Removed both containers, the `backend_postgres_data` volume, and the Compose network (`remaining_containers=0`).

### 5. Secret-Safety Check

- **Command (from repository root):**
  ```powershell
  node scripts/harness/check-secrets.mjs
  ```
- **Result:** Verified `0` hardcoded secrets or committed `.env` files.

---

## Scope & Rollback Posture

- **Phase 2 Scope Respected:** Zero business entities, zero `/api/v1` endpoints, zero Flyway business migrations under `src/main/resources/db/migration`, zero Keycloak authentication flows or Groq integrations, and zero production hosting vendor selection.
- **Rollback:** Because Phase 2 introduces only the isolated backend foundation and non-canonical test fixtures without production data or business migrations, rollback is a clean Git revert of the foundation branch/commit.
