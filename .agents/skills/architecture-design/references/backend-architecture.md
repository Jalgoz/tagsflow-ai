# Backend Architecture Reference (TagsFlow AI)

Load this reference **only** when `component` is `backend` or `shared-contract`.

## 1. Right-Sized Modular Monolith Baseline

- **Target scale:** ≤20 combined `ACTIVE` + pending `INVITED` memberships per workspace, ~50–100 concurrent users initially, single region, single application instance, low operating cost.
- **Explicitly out of scope (do NOT design for Cloud MVP):** microservices, Kafka, RabbitMQ, Redis without measured evidence, Kubernetes, multi-region, offline sync, WebSockets/realtime, custom workflows, billing, attachments, comments, chat, autonomous AI mutations, OpenAI/Anthropic implementation.
- **Evolution trigger guidance:** Modular monolith with Spring Modulith keeps module boundaries explicit so high-load capabilities can be scaled vertically, cached, or extracted ONLY when real telemetry (latency, throughput, or DB contention) proves the need.

## 2. Approved Dependency Matrix (Strict Gate)

- **Java:** 17
- **Build:** Maven Wrapper (`./mvnw`)
- **Framework:** Spring Boot `4.1.x` target (`4.0.5` ONLY after a documented compatibility-gate failure with recorded evidence)
- **Modularity:** Spring Modulith `2.1.x`
- **Web & Contract:** Spring MVC, REST `/api/v1`, OpenAPI 3.1 (`springdoc-openapi` `3.0.3` or compatible patch), Jackson 3
- **Persistence:** PostgreSQL `18.x`, Spring Data JPA / Hibernate, Flyway
- **Identity:** Keycloak `26.7.x` (OIDC Authorization Code Flow + PKCE, Spring Boot as BFF/confidential client)
- **Testing:** JUnit `6.1.2`, AssertJ, Mockito, **PostgreSQL Testcontainers** (NEVER H2), WireMock, Spring Modulith boundary tests
- **Observability:** Actuator, Micrometer, structured logging, OpenTelemetry preparation (with strict secret/raw-content redaction)

## 3. Named Modules & Lightweight Hexagonal Seams

Initial Spring Modulith modules under `backend/`:
`identity`, `workspace`, `project`, `workitem`, `catalog`, `insights`, `ai`, `migration`, `audit`, `shared`, `configuration`.

Inside each business module:
- `domain`: entities, value objects, invariants, ports — **MUST NOT import Spring, JPA, Jackson, HTTP, Keycloak, Groq, or PostgreSQL**.
- `application`: transactional use cases orchestrating domain rules and ports.
- `adapter.in`: REST controllers, OpenAPI DTOs, request validation, RFC 9457 Problem Details mapping.
- `adapter.out`: JPA entities/repositories, Keycloak/Groq HTTP clients, crypto/clock adapters.
- `shared`: genuine cross-cutting primitives ONLY (never a business-logic dumping ground).

## 4. API, Consistency & Security Design Rules

- **Strict model separation:** HTTP DTOs ≠ Domain Models ≠ JPA Entities (JPA entities MUST NEVER be returned from controllers).
- **Identifiers & time:** External UUIDs, UTC timestamps (`TIMESTAMPTZ`), business start/due dates (`DATE`).
- **Errors:** RFC 9457 Problem Details with stable machine-readable error code, `correlationId`, and `fieldErrors`.
- **Tenant isolation (IDOR prevention):** Every query and mutation scopes by `workspaceId` and project access policy *in the query*, never post-query filtering.
- **Concurrency & idempotency:** Optimistic locking with `expectedVersion` (stale write → `409 RESOURCE_VERSION_CONFLICT`); transactional aggregates; `Idempotency-Key` for AI accepted batches and local-data imports.
- **BYOK Groq security:** User-owned credentials encrypted with AES-256-GCM under an env master key, write-only over HTTP, zero secrets/tokens/cookies/prompts/raw responses in logs, traces, errors, or audit records.
