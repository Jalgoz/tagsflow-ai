# problem-details-error-contract Specification

## Purpose
Define the standardized RFC 9457 Problem Details (`application/problem+json`) HTTP error envelope, stable machine-readable error code catalog, anti-IDOR and optimistic-locking semantics, and zero-leak diagnostic redaction invariants across `/api/v1`.

## Requirements

### Requirement: Standardized RFC 9457 Problem Details error envelope
Every error response returned by `/api/v1` endpoints (4xx and 5xx) SHALL conform to RFC 9457 Problem Details (`application/problem+json`) with standard fields (`type`, `title`, `status`, `detail`, optional `instance`), a stable machine-readable `code`, a `correlationId`, and `fieldErrors` on validation failures.

#### Scenario: Request fails input or schema validation
- **WHEN** a client sends a request with missing required fields, invalid formats, out-of-range values, or invalid enum values
- **THEN** the server responds with an HTTP 4xx `application/problem+json` payload
- **THEN** the payload includes `type`, `title`, `status`, `detail`, a stable validation `code`, `correlationId`, and a non-empty `fieldErrors` list identifying each failing `field` and safe validation `message`

#### Scenario: Malformed JSON or unsupported HTTP method is received
- **WHEN** a client sends syntactically invalid JSON, an unsupported `Content-Type`, or an unsupported HTTP method to an `/api/v1` route
- **THEN** the server responds with `application/problem+json` containing the matching HTTP status, a stable machine-readable `code`, and `correlationId`
- **THEN** no raw parser stack trace or internal framework class name is returned

#### Scenario: Unexpected internal error occurs
- **WHEN** an unhandled server error prevents completing an `/api/v1` request
- **THEN** the server responds with HTTP `500` `application/problem+json`
- **THEN** the response includes a generic safe `detail`, a stable internal error `code`, and `correlationId` for server-side investigation

### Requirement: Stable machine-readable error code catalog and HTTP semantics
The Problem Details contract SHALL define a stable catalog of machine-readable error codes mapped consistently across all backend modules to anti-IDOR, authorization, optimistic concurrency, validation, capacity, idempotency, rate-limit, and provider error semantics.

#### Scenario: Stale expectedVersion triggers optimistic locking conflict
- **WHEN** a mutation submits an `expectedVersion` older than the persisted version
- **THEN** the response status is `409` with `Content-Type: application/problem+json`
- **THEN** `code` equals `RESOURCE_VERSION_CONFLICT` and `correlationId` is present

#### Scenario: Unauthorized or cross-workspace UUID is requested
- **WHEN** a caller requests or mutates a resource UUID outside their authorized workspace or assigned projects, or targets a non-existent UUID
- **THEN** the response status is `404` with `code` equal to `RESOURCE_NOT_FOUND`
- **THEN** the error payload is indistinguishable from a genuinely non-existent UUID and does not reveal resource existence or fields

#### Scenario: Workspace member lacks role permission within authorized scope
- **WHEN** an authenticated caller has access to the workspace/project scope but lacks the role required for the operation (or fails CSRF verification on a cookie-authenticated mutation)
- **THEN** the response status is `403` with `code` equal to `FORBIDDEN`
- **THEN** the response includes `correlationId` and omits internal authorization policy details

#### Scenario: Cloud MVP domain, capacity, idempotency, rate-limit, and provider errors occur
- **WHEN** a request fails due to unauthenticated access (`401`), workspace capacity >20 or invariant/idempotency conflict (`409`), rate limit exceeded (`429`), unsupported AI provider, or upstream failure (`5xx`)
- **THEN** the Problem Details catalog provides a distinct, stable machine-readable `code` with `correlationId` and safe `detail`

### Requirement: Zero-leak diagnostic and secret redaction invariant
Problem Details responses (`type`, `title`, `detail`, `instance`, `code`, `fieldErrors`, and extension fields) SHALL NEVER disclose stack traces, class names, SQL internals, session cookies, CSRF/OIDC tokens, authorization codes, invitation tokens, BYOK secrets, or raw AI prompts/responses.

#### Scenario: Persistence or SQL failure triggers an error response
- **WHEN** a database constraint violation or persistence error occurs during request handling
- **THEN** the returned Problem Details payload contains only a safe business/validation message, stable `code`, and `correlationId`
- **THEN** SQL queries, constraint internals, table names, and stack traces are absent from the HTTP response

#### Scenario: Validation fails on a credential or sensitive field
- **WHEN** a request fails validation on a field carrying an API key, token, secret, or credential
- **THEN** `fieldErrors` identifies the failing field name and validation rule
- **THEN** the rejected secret value is redacted and never echoed in `fieldErrors`, `detail`, or logs

#### Scenario: Upstream identity or AI provider error is normalized
- **WHEN** an external identity or AI provider returns an error payload
- **THEN** the backend maps it to a safe, stable Problem Details response with `correlationId`
- **THEN** raw provider payloads, authorization headers, cookies, and raw prompt/response text are excluded
