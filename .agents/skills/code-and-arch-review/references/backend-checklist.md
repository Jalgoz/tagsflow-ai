# Backend Code & Architecture Review Checklist

Load this checklist **only** when reviewing changes in `backend/`.

## Architecture & Module Boundaries (Blocker if violated)
- [ ] `domain` package has zero imports from Spring, JPA/Jakarta Persistence, Jackson, HTTP/Servlet, Keycloak, Groq, or PostgreSQL.
- [ ] Spring Modulith module boundaries are declared and verified (no forbidden cross-module shortcuts).
- [ ] `shared` contains only cross-cutting primitives (no business rules).
- [ ] JPA entities are NEVER exposed directly as HTTP request/response DTOs.
- [ ] Approved dependency matrix respected (Java 17, Spring Boot 4.1.x target — 4.0.5 only with documented human-approved fallback, Spring Modulith 2.1.x, JUnit 6.1.2, PostgreSQL 18.x).

## Java Craft, Reuse & Dependencies (Major if violated)
- [ ] Follows `.harness/engineering-standards.md` (SOLID/DIP, constructor injection — no field `@Autowired`, zero raw/untyped collections, zero magic strings/numbers — use enums/constants/typed properties).
- [ ] Every production Java class, record, enum, and method includes concise Javadoc (`/** ... */`) in clear, plain B2-level English explaining its purpose and behavior (all code comments in English).
- [ ] Immutable value objects/DTOs (Java `record` where appropriate); no hidden mutation of shared state or method parameters.
- [ ] Reuses existing module/shared helpers rather than duplicating logic; extracts repeated non-trivial logic cleanly without polluting `shared` with business rules.
- [ ] Checked `backend/pom.xml`: zero duplicate libraries or unapproved dependency drift.

## API, Persistence & Concurrency (Blocker/Major if violated)
- [ ] Endpoints live under `/api/v1` and align with the canonical OpenAPI 3.1 contract (once Phase 3 begins).
- [ ] Errors use RFC 9457 Problem Details with stable error code, `correlationId`, and `fieldErrors`.
- [ ] External IDs are UUIDs, timestamps are UTC, business dates use `DATE`.
- [ ] Queries and mutations are workspace-scoped in the database query (no post-query filtering).
- [ ] Relevant mutations enforce optimistic locking via `expectedVersion` (`409 RESOURCE_VERSION_CONFLICT`).
- [ ] Aggregate operations are transactional; AI batches and local-data imports enforce idempotency.

## Security, Config & Diagnostics (Blocker if violated)
- [ ] Zero hardcoded secrets, credentials, `.env` files, or personal data in diff.
- [ ] Missing required secrets fail safely without echoing secret values.
- [ ] Logs, errors, traces, Actuator, and audit events redact secrets, tokens, cookies, keys, and raw AI prompts/responses.

## Tests (Blocker/Major if violated)
- [ ] Integration tests use **PostgreSQL Testcontainers** — NEVER H2.
- [ ] Spring Modulith boundary tests include negative verification that forbidden access fails.
- [ ] No disabled/skipped tests (`@Disabled`) hiding failures.
