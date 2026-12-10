## Why

`tagsflow-ai-backend` needs a reproducible, independently verifiable technical foundation before it can own the Cloud MVP HTTP contract or business capabilities. Phase 2 establishes that foundation and proves the approved dependency combination is viable without quietly changing the Cloud product contract.

## What Changes

- Establish the future Java 17/Spring Boot modular-monolith foundation for the separate backend repository, including Maven Wrapper direction, module boundaries, lightweight hexagonal conventions, configuration boundaries, and a testable bootstrap structure.
- Define and verify the approved compatibility gate: Spring Boot 4.1.x target; Spring Boot 4.0.5 only as a documented fallback; Spring Modulith 2.1.x; JUnit 6.1.2; PostgreSQL 18.x; Keycloak 26.7.x; `springdoc-openapi` 3.0.3 or a compatible patch; and OpenAPI 3.1.
- Require recorded evidence for interoperability among Spring Boot, `springdoc-openapi`/Swagger UI, Jackson 3, OpenAPI Generator, and JUnit 6.1.2 before later phases depend on them.
- Establish quality, configuration, secret-handling, logging, and local-dependency boundaries that later focused changes must preserve.
- Preserve the Cloud MVP contract from `Jalgoz/tagsflow-ai`; this change does not introduce business product behavior, canonical endpoint schemas, database business tables, authentication flows, or frontend changes.

## Capabilities

### New Capabilities

- `backend-foundation`: The modular-monolith bootstrap, module-boundary conventions, configuration/secret boundaries, local-development posture, and quality baseline for future backend changes.
- `backend-compatibility-gate`: The explicit approved-version matrix and evidence gate that controls whether the backend stack may proceed or requires a documented fallback decision.

### Modified Capabilities

- None. No existing backend capability requirements exist yet, and the frontend-owned Cloud MVP contract remains unchanged.

## Impact

Future implementation will add the backend build/bootstrap structure, approved dependencies, module-boundary verification, test foundations, and local dependency configuration in this repository. It does not create business endpoints or a canonical OpenAPI surface yet; Phase 3 owns the API contract, and Phases 4–13 remain separate focused changes.
