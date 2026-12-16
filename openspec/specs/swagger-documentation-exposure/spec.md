# swagger-documentation-exposure Specification

## Purpose
Define environment-gated Swagger UI and OpenAPI 3.1 documentation exposure rules so interactive API docs are enabled in development and staging profiles while remaining closed by default in production with zero secret or internal-entity leakage.

## Requirements

### Requirement: Environment-gated Swagger UI and OpenAPI documentation exposure
Interactive Swagger UI and machine-readable OpenAPI 3.1 documentation endpoints SHALL be enabled in local development and staging/non-production verification profiles to support API inspection and contract verification.

In production profiles, Swagger UI and public OpenAPI schema endpoints SHALL be disabled or access-protected by default so internal API documentation is not publicly exposed on the internet.

#### Scenario: Development or staging environment serves API documentation
- **WHEN** the backend runs in an approved development or staging environment
- **THEN** Swagger UI and the OpenAPI 3.1 specification endpoint are reachable
- **THEN** developers and verification tools can inspect the `/api/v1` contract and shared RFC 9457 Problem Details schemas

#### Scenario: Production environment blocks public API documentation by default
- **WHEN** the backend runs in the production profile with default configuration
- **THEN** public unauthenticated requests to Swagger UI or OpenAPI specification endpoints are rejected or unavailable
- **THEN** production REST endpoints under `/api/v1` continue operating independently of documentation UI availability

### Requirement: Documentation accuracy and zero-secret posture
Exposed OpenAPI 3.1 documents and Swagger UI metadata SHALL accurately represent the canonical `/api/v1` contract DTOs and Problem Details error schemas without exposing persistence entities, internal implementation classes, or undocumented projections.

API documentation, schema examples, and Swagger configuration SHALL NOT contain real credentials, API keys, OIDC client secrets, session cookies, tokens, or production secret values.

#### Scenario: OpenAPI document is inspected in Swagger UI
- **WHEN** an authorized developer views the OpenAPI 3.1 contract through Swagger UI
- **THEN** every documented schema reflects canonical HTTP contract DTOs and RFC 9457 Problem Details structures
- **THEN** no JPA/persistence entity internals or secret example values appear in the documentation
