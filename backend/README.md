# TagsFlow AI Backend

Java 17 Spring Boot modular monolith (`com.tagsflow:tagsflow-backend`, root package `com.tagsflow.backend`) for the TagsFlow AI Cloud MVP.

## Prerequisites

- **Java 17** (Temurin / OpenJDK 17)
- **Docker** with **Docker Compose v2** (required for local PostgreSQL + Keycloak and `./mvnw verify` Testcontainers integration probes)
- **Maven Wrapper** (`./mvnw` / `.\mvnw.cmd`) is bundled in this directory — no global Maven installation is required
- **No paid licenses** are required for local development (open-source JDK, Maven Wrapper, PostgreSQL, Keycloak, and Testcontainers). Production hosting is not assumed permanently free and remains a deferred Phase 13 decision.

## Local Environment Setup

Copy the non-secret template before starting local dependencies:

```bash
cp .env.example .env
```

Edit `.env` locally if you need custom ports or credentials. `.env` is git-ignored and **must never be committed**.

### Default Local Ports

| Service | Default Port | Env Override | Notes |
| :--- | :--- | :--- | :--- |
| PostgreSQL `18.3` | `5432` | `POSTGRES_PORT` | Hosts separate `tagsflow` and `keycloak` databases |
| Keycloak `26.7.5` | `8180` | `KEYCLOAK_PORT` | Backed by the dedicated `keycloak` database (`start-dev`) |
| Backend (Spring Boot) | `8080` | `BACKEND_PORT` | Safe-by-default Actuator (`/actuator/health` only) |
| Frontend (Vite) | `5173` | — | Run from `../frontend` |

## Local Dependencies (Docker Compose)

PostgreSQL `18.3-alpine` mounts its persistent volume at `/var/lib/postgresql` (PostgreSQL 18 layout) and runs `docker/postgres/init-databases.sh` on first initialization so `tagsflow` and `keycloak` remain isolated databases.

### Validate Compose Configuration

```bash
docker compose --env-file .env.example config --quiet
```

### Start Services

```bash
docker compose up -d
```

To test without creating a `.env` file, pass `--env-file .env.example`:

```bash
docker compose --env-file .env.example up -d
```

### Stop & Clean Teardown

Stop containers while preserving the PostgreSQL volume:

```bash
docker compose down
```

Stop containers **and** delete the local PostgreSQL volume for a clean reset:

```bash
docker compose down -v
```

## Running Tests & Verification

Surefire runs fast, no-Docker unit and architecture tests (`*Test.java`). Failsafe runs Docker-backed PostgreSQL 18 Testcontainers integration probes (`*IT.java`). H2 is never used as a PostgreSQL substitute.

### Fast Suite (No Docker Required)

- **Git Bash / Linux / macOS:**
  ```bash
  bash ./mvnw --batch-mode test
  ```
- **Windows PowerShell:**
  ```powershell
  .\mvnw.cmd --batch-mode test
  ```

### Full Verification Suite (Requires Docker)

Runs OpenAPI 3.1 compatibility code generation, all `*Test` unit/architecture checks, and all `*IT` PostgreSQL 18 Testcontainers + Flyway probes:

- **Git Bash / Linux / macOS:**
  ```bash
  bash ./mvnw --batch-mode verify
  ```
- **Windows PowerShell:**
  ```powershell
  .\mvnw.cmd --batch-mode verify
  ```

> **Windows note:** When invoking `./mvnw` via `bash` on Windows, use Git Bash (`"C:\Program Files\Git\bin\bash.exe" ./mvnw --batch-mode verify`) rather than WSL `bash`.

## Spring Profiles

- **`default` (`application.yml`):** Safe-by-default baseline. Swagger UI and `/v3/api-docs` are disabled; Actuator exposes only `/actuator/health` (`show-details=never`, `show-components=never`, liveness/readiness probes enabled); structured JSON logs emit `correlationId` with sensitive-value redaction.
- **`local` (`application-local.yml`):** Connects to local Docker Compose PostgreSQL via `POSTGRES_*` environment variables.
- **`compat` (`application-compat.yml`):** Non-production compatibility-gate profile enabling `springdoc-openapi` (`openapi_3_1`) and Swagger UI for verification only.
- **`prod` (`application-prod.yml`):** Strict configuration validation (`tagsflow.security.strict-secrets=true`) backed by `@Validated @ConfigurationProperties` and a custom `FailureAnalyzer` that fails fast on missing/blank required secrets without echoing secret values.

## Rollback & Scope Posture

Phase 2 establishes the modular-monolith foundation, compatibility gate, and local infrastructure seams only — it defines no business database migrations, production data, or canonical `/api/v1` endpoints. Rollback of this foundation is a clean Git revert of the isolated foundation branch/commit. Production hosting vendor selection, sizing, and production secret management remain deferred to Phase 13.
