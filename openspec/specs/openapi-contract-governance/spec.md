# openapi-contract-governance Specification

## Purpose
Define canonical OpenAPI 3.1 contract ownership under `backend/`, `/api/v1` REST conventions, DTO/domain/persistence separation, synchronized `frontend/` snapshot governance, and shared concurrency/idempotency primitives.

## Requirements

### Requirement: Canonical OpenAPI 3.1 contract ownership under /api/v1
The backend (`backend/`) SHALL own the single canonical OpenAPI 3.1 specification for TagsFlow AI Cloud HTTP APIs under `/api/v1`. HTTP request/response DTOs SHALL stay separate from domain and persistence models, and any `frontend/` contract snapshot SHALL be a synchronized downstream artifact rather than a competing source of truth.

#### Scenario: Canonical OpenAPI 3.1 contract is published under /api/v1
- **WHEN** the backend OpenAPI 3.1 contract is authored or updated
- **THEN** all functional Cloud API paths reside under `/api/v1`
- **THEN** request and response payloads reference explicit contract DTO schemas rather than persistence entities or internal framework projections

#### Scenario: Frontend contract snapshot boundary is evaluated
- **WHEN** the frontend requires HTTP contract types or client definitions in future Cloud phases
- **THEN** it consumes a snapshot synchronized from the canonical OpenAPI 3.1 contract owned by `backend/`
- **THEN** `frontend/` does not define competing endpoint paths, status codes, or error envelopes

#### Scenario: Phase 3 preserves local-first frontend posture
- **WHEN** Phase 3 is completed
- **THEN** the existing frontend application continues operating against `tagsflow_ai_db_v1` without premature HTTP adapter migration

### Requirement: Canonical API data, identifier, and temporal conventions
The canonical OpenAPI 3.1 contract SHALL enforce uniform primitive conventions across all Cloud API schemas: UUID external identifiers, UTC `date-time` timestamps, calendar `date` (`DATE`) business dates, and closed Cloud MVP workflow/priority enumerations.

#### Scenario: External identifiers and timestamps are modeled in the contract
- **WHEN** a contract schema defines an external resource identifier or lifecycle timestamp
- **THEN** the identifier schema specifies UUID format (`type: string`, `format: uuid`) rather than sequential numeric or internal surrogate keys
- **THEN** point-in-time lifecycle timestamps specify UTC `date-time` representation

#### Scenario: Business start and due dates are modeled in the contract
- **WHEN** a contract schema defines a project, task, or subtask `startDate` or `dueDate`
- **THEN** the schema specifies calendar `date` format (`YYYY-MM-DD`, corresponding to `DATE`) without time-of-day or timezone offset

#### Scenario: Closed workflow enumerations are preserved
- **WHEN** the contract defines status or priority fields for projects or work items
- **THEN** project statuses remain `active`, `paused`, `completed`, task/subtask statuses remain `backlog`, `todo`, `in_progress`, `blocked`, `review`, `done`, and priorities remain `low`, `medium`, `high`, `urgent`
- **THEN** custom workflow status values are excluded from the contract

### Requirement: Shared optimistic concurrency and idempotency contract conventions
The canonical OpenAPI 3.1 contract SHALL define reusable conventions for optimistic concurrency (`version` on mutable aggregate responses and `expectedVersion` on relevant mutations) and idempotent command execution (`Idempotency-Key` header on batch and import mutations).

#### Scenario: Optimistic concurrency convention is applied to a versioned mutation
- **WHEN** a client submits a versioned mutation (including status-only Kanban moves and checklist mutations via their parent aggregate) with a stale `expectedVersion`
- **THEN** the contract specifies an HTTP `409` Problem Details response with error code `RESOURCE_VERSION_CONFLICT`
- **THEN** the aggregate state remains unchanged

#### Scenario: Idempotency-Key is reused with an identical request
- **WHEN** an idempotent operation (batch AI-accepted creation or local-data import) is retried with the same `Idempotency-Key` and identical request identity/payload
- **THEN** the contract specifies returning the original operation outcome without creating duplicate records

#### Scenario: Idempotency-Key is reused with a conflicting request
- **WHEN** a client submits the same `Idempotency-Key` with a different request payload or target identity
- **THEN** the contract specifies rejecting the request safely with a Problem Details error without overwriting the original outcome

### Requirement: Phase 3 contract scope boundary
Phase 3 SHALL establish the canonical OpenAPI 3.1 contract structure, shared schemas, header/parameter conventions, and error representations without introducing functional business endpoints, business database tables, Keycloak authentication flows, or frontend UI changes.

#### Scenario: Phase 3 contract is audited for scope creep
- **WHEN** Phase 3 artifacts are reviewed
- **THEN** no functional endpoints for authentication/session, workspaces, invitations, projects, tasks, subtasks, tags, AI generation, or `LocalDataImport` are defined
- **THEN** business domain schemas and endpoints remain deferred to Phases 4–11
