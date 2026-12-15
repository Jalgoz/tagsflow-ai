## Why

Phase 2 (`establish-backend-foundation`) established the reproducible modular-monolith bootstrap and verified framework compatibility under `backend/`. Before Phase 4 introduces Keycloak BFF authentication/session endpoints and Phases 5–11 add workspace, project, work-item, AI, and migration APIs, the monorepo needs a single canonical OpenAPI 3.1 contract foundation, a standardized RFC 9457 Problem Details error contract, and environment-gated Swagger UI exposure. Defining this contract slice first prevents ad-hoc endpoint shapes, inconsistent error payloads, persistence-entity leakage, or accidental public API documentation in production.

## What Changes

- Establish canonical OpenAPI 3.1 contract governance under `backend/` for all future REST endpoints under `/api/v1`, keeping HTTP request/response DTOs separate from domain and persistence models and establishing the ownership boundary for the synchronized `frontend/` contract snapshot.
- Standardize shared API data and cross-cutting request/response conventions derived from `define-tagsflow-ai-cloud-mvp`: external UUID identifiers, UTC `date-time` timestamps, ISO-8601 `date` (`DATE`) business dates, closed workflow/priority enumerations, optimistic concurrency (`version` / `expectedVersion`), and `Idempotency-Key` conventions.
- Establish the standardized RFC 9457 Problem Details (`application/problem+json`) error contract with stable machine-readable error codes, `correlationId`, structured `fieldErrors` for validation failures, consistent anti-IDOR (`404 RESOURCE_NOT_FOUND` vs `403 FORBIDDEN`) and optimistic-locking (`409 RESOURCE_VERSION_CONFLICT`) semantics, and strict zero-leak redaction.
- Establish environment-gated Swagger UI and OpenAPI document exposure rules so interactive documentation is available in development and staging environments and disabled or protected by default in production.
- Preserve existing frontend local-first behavior (`tagsflow_ai_db_v1`) and Phase 2's closed-by-default operational baseline; no business endpoints, business database tables, authentication flows, or frontend HTTP migrations are introduced in this change.

## Capabilities

### New Capabilities

- `openapi-contract-governance`: Canonical OpenAPI 3.1 ownership under `backend/`, `/api/v1` REST baseline, DTO/domain/persistence separation at the HTTP boundary, synchronized frontend snapshot rules, UUID/UTC/`DATE` conventions, and shared `expectedVersion`/`Idempotency-Key` contract conventions.
- `problem-details-error-contract`: Standardized RFC 9457 Problem Details (`application/problem+json`) error schema, stable machine-readable error code catalog, `correlationId`, validation `fieldErrors`, anti-IDOR/concurrency HTTP status semantics, and zero-leak diagnostic invariants.
- `swagger-documentation-exposure`: Environment-gated Swagger UI and OpenAPI 3.1 documentation availability (enabled in development/staging, disabled or protected by default in production) with zero secret or internal-entity exposure.

### Modified Capabilities

- None. This change derives directly from the approved Cloud MVP contract (`define-tagsflow-ai-cloud-mvp`) and builds on the Phase 2 technical foundation (`establish-backend-foundation`) without altering existing local-first frontend capabilities.

## Invariantes de negocio

1. **Single Source of Truth for the HTTP Contract:** `backend/` owns the canonical OpenAPI 3.1 specification under `/api/v1`; any contract snapshot under `frontend/` is a downstream synchronized artifact and MUST NOT become a competing source of truth.
2. **Strict Model Separation:** HTTP request/response DTOs, domain models, and persistence entities remain strictly separate; persistence entities and internal schema details MUST NEVER be exposed at the HTTP boundary.
3. **Uniform Error & Correlation Envelope:** Every HTTP error response under `/api/v1` conforms to RFC 9457 Problem Details (`application/problem+json`) with a stable machine-readable `code`, `correlationId`, and (for validation failures) structured `fieldErrors`.
4. **Anti-IDOR Non-Disclosure Semantics:** Out-of-scope or unknown workspace/project/resource identifiers return HTTP `404 RESOURCE_NOT_FOUND` without disclosing existence or contents; HTTP `403 FORBIDDEN` is reserved for insufficient role permissions within an already-authorized workspace/project scope.
5. **Optimistic Concurrency & Idempotency Contracts:** Mutable aggregate responses expose `version`, relevant mutations require `expectedVersion` (failing stale updates with HTTP `409 RESOURCE_VERSION_CONFLICT`), and batch/import commands require `Idempotency-Key` with safe replay and conflict rejection.
6. **Zero-Leak Diagnostics:** Public error payloads, validation `fieldErrors`, and OpenAPI/Swagger documentation MUST NEVER expose stack traces, internal class/SQL details, session cookies, CSRF tokens, OIDC tokens, authorization codes, invitation tokens, BYOK API keys, raw AI prompts, or raw AI responses.
7. **Closed-by-Default Production Documentation:** Swagger UI and OpenAPI schema endpoints are enabled for development and staging verification and MUST NOT be publicly exposed by default in production.
8. **Preserved Domain & Temporal Primitives:** External IDs are UUIDs, timestamps are UTC `date-time`, business dates (`startDate`, `dueDate`) are calendar `DATE` (`format: date`) without timezone shifts, and workflow/priority values remain closed Cloud MVP enumerations.

## Exclusiones (Non-Goals)

- Implementing Keycloak OIDC BFF login/session/CSRF flows or `/api/v1/auth/*` endpoints (deferred to Phase 4).
- Defining or implementing business entities, Flyway business migrations, or functional endpoints for workspaces, invitations, projects, tasks, subtasks, tags, dashboard insights, BYOK AI, or `LocalDataImport` (deferred to Phases 5–11).
- Migrating `frontend/src/` adapters from `tagsflow_ai_db_v1` to HTTP or altering local-first frontend UI behavior.
- Adding custom workflow statuses, custom roles, offline sync, WebSockets, or public third-party APIs.
- Prescribing low-level Java class layouts, controller-advice internals, Maven plugin parameters, or Spring configuration details (owned by `Architect` in `design.md`).

## Impact

- **Compatibility & Rollback Boundary:** Phase 3 operates strictly within the OpenAPI 3.1 / `springdoc-openapi` / `openapi-generator-maven-plugin` / Jackson 3 compatibility baseline verified in Phase 2 (`establish-backend-foundation`). Adding contract governance, Problem Details formatting, and profile-gated documentation introduces no business database migrations and no destructive schema changes, allowing safe rollback without data migration impact.
- **Downstream Impact:** Future focused changes (Phases 4–11) will extend the canonical OpenAPI 3.1 contract established here, reuse its Problem Details and concurrency/idempotency schemas, and synchronize the frontend client snapshot when HTTP adapters are introduced.
