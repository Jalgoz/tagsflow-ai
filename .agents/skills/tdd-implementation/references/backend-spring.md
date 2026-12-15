# Backend Implementation Reference (Java 17 + Spring Boot 4.1.x + Spring Modulith)

Load this reference **only** when implementing slices under `backend/`.

## 1. Approved Dependency & Compatibility Matrix
- **Java 17** + Maven Wrapper (`./mvnw`).
- **Spring Boot `4.1.x` target** (`4.0.5` permitted ONLY after a documented compatibility-gate failure approved by the human).
- **Spring Modulith `2.1.x`**, Spring MVC, Spring Data JPA/Hibernate, Flyway, PostgreSQL `18.x`, Keycloak `26.7.x`, `springdoc-openapi` `3.0.3` (or compatible patch), OpenAPI `3.1`, Jackson `3`.
- **Testing:** JUnit `6.1.2`, AssertJ, Mockito, **PostgreSQL Testcontainers** (NEVER H2), WireMock, Spring Modulith boundary verification.
- Never silently drift versions or substitute H2 for PostgreSQL.

## 2. Hexagonal Module Purity
- Named modules: `identity`, `workspace`, `project`, `workitem`, `catalog`, `insights`, `ai`, `migration`, `audit`, `shared`, `configuration`.
- `domain` package MUST NOT import Spring, JPA/Jakarta Persistence, Jackson, HTTP/Servlet, Keycloak, Groq, or PostgreSQL classes.
- `shared` contains only small cross-cutting primitives — never business rules or shortcuts across modules.
- Enforce boundaries with Spring Modulith verification tests (including negative tests proving forbidden cross-module imports fail).
- **Mandatory Javadoc (English, B2 level):** Document every production Java class, interface, record, enum, and method (including non-trivial private helpers) with concise Javadoc (`/** ... */`) in clear, plain B2-level English explaining what it does. Always write code comments in English.

## 3. API, Persistence & Concurrency Standards
- REST lives under `/api/v1`; canonical OpenAPI 3.1 contract lives under `backend/`.
- Strict separation: HTTP DTOs ≠ Domain Models ≠ JPA Entities. **Never** return JPA entities directly from controllers.
- External IDs: UUIDs; timestamps: UTC (`Instant` / `TIMESTAMPTZ`); business start/due dates: `LocalDate` (`DATE`).
- Errors: RFC 9457 Problem Details with stable machine-readable error codes, `correlationId`, and `fieldErrors`.
- Tenant isolation (IDOR prevention): scope every business query and mutation by `workspaceId` and project access policy inside the database query — never post-query filtering.
- Concurrency & idempotency: optimistic locking with `expectedVersion` (stale updates → `409 RESOURCE_VERSION_CONFLICT`); `@Transactional` on aggregate use cases; `Idempotency-Key` on AI accepted batches and local-data imports.

## 4. Security, BYOK & Zero-Leak Diagnostics
- Keycloak owns authentication (OIDC + PKCE, Spring Boot BFF confidential client, `Secure`/`HttpOnly` session cookies + CSRF); TagsFlow owns workspace/role/project authorization.
- User-owned Groq keys: AES-256-GCM encrypted under env master key, write-only over HTTP.
- Missing required secrets MUST fail safely on startup/configuration without echoing secret values.
- Never log, trace, return, or audit secrets, API keys, tokens, cookies, authorization codes, raw AI prompts, or raw AI responses.
- Run verification from `backend/` (once `pom.xml` exists): `bash ./mvnw --batch-mode verify`.
