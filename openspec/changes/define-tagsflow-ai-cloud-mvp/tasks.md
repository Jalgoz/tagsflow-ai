This task list is a capability-level roadmap for future focused OpenSpec changes. The unchecked items are intentionally not production implementation work for `define-tagsflow-ai-cloud-mvp`; this change defines and records the slices that may be proposed later.

## 1. Contract review and change slicing

- [ ] 1.1 Review and approve the Cloud MVP product contract, AI/BYOK contract, and local-data migration contract with product and backend owners.
- [ ] 1.2 Confirm the repository ownership hierarchy, canonical OpenAPI ownership, frontend contract-snapshot policy, and decision-log update process.
- [ ] 1.3 Preserve `define-tagsflow-ai-mvp`, the canonical frontend specifications, archived frontend changes, unrelated working-tree changes, and the current user-visible frontend behavior.

## 2. Phase 2 - Backend foundation

- [ ] 2.1 Create a focused backend-foundation change for the separate `Jalgoz/tagsflow-ai-backend` repository using Java 17, Spring Boot, Spring MVC, Maven Wrapper, and the approved modular-monolith baseline.
- [ ] 2.2 Define the `identity`, `workspace`, `project`, `workitem`, `catalog`, `insights`, `ai`, `migration`, `audit`, `shared`, and `configuration` module boundaries with Spring Modulith verification.
- [ ] 2.3 Define the local Docker Compose dependencies, environment configuration contract, deterministic non-production seed strategy, and domain independence checks.

## 3. Phase 3 - OpenAPI, Problem Details, and Swagger

- [ ] 3.1 Create a focused API-contract change for the canonical OpenAPI 3.1 document under `/api/v1` and its review/versioning policy.
- [ ] 3.2 Define RFC 9457 Problem Details, stable error codes, `correlationId`, `fieldErrors`, and safe error-redaction behavior.
- [ ] 3.3 Establish the generated or synchronized frontend OpenAPI/client snapshot and the development/staging-only Swagger UI exposure policy.

## 4. Phase 4 - Identity, BFF, and session

- [ ] 4.1 Define the Keycloak realm/client integration for OIDC Authorization Code Flow with PKCE, including callback, logout, and identity synchronization boundaries.
- [ ] 4.2 Define the Spring Boot BFF confidential-client session, Secure/HttpOnly cookie, same-origin request model, and CSRF protection.
- [ ] 4.3 Verify that React stores no access token, refresh token, authorization code, or raw identity-provider secret and cover the session boundary with security tests.

## 5. Phase 5 - Workspaces, roles, and invitations

- [ ] 5.1 Define Cloud workspace creation, first-login personal workspace behavior, OWNER/ADMIN/MEMBER role policies, and the 20-membership capacity rule.
- [ ] 5.2 Define invitation lifecycle, pre-account invitations, single-use expiry, pending memberships, owner-preservation rules, and project membership management.
- [ ] 5.3 Verify tenant isolation, MEMBER project restrictions, collaboration authorization, IDOR prevention, and assignment cleanup through focused integration/security tests.

## 6. Phase 6 - Projects end to end

- [ ] 6.1 Define and implement a focused project capability covering Cloud project persistence, dates, scope fields, status, project memberships, optimistic versioning, and authorized CRUD.
- [ ] 6.2 Adapt the frontend Projects and Project Detail flows to the authenticated HTTP/BFF contract while preserving existing tabs, validation, confirmation, toast, and error behavior.
- [ ] 6.3 Verify project authorization, relational task ownership, stale-version handling, and frontend query/error states without introducing local/cloud dual writes.

## 7. Phase 7 - Catalog and assignments

- [ ] 7.1 Define workspace-scoped reusable tags, normalized uniqueness, tag filtering, and authorized catalog operations.
- [ ] 7.2 Define project membership and one-assignee task/subtask assignment rules, including member removal and unassignment cleanup.
- [ ] 7.3 Adapt Members, Tags, and assignment controls to real memberships while preserving required markers, confirmation dialogs, success feedback, and missing-reference handling.

## 8. Phase 8 - Tasks, subtasks, and checklist

- [ ] 8.1 Define the Cloud workitem aggregate for tasks, one-level subtasks, ordered checklist items, fixed statuses, priorities, dates, tags, assignees, and expected versions.
- [ ] 8.2 Deliver focused task/subtask/checklist API and application changes with transactional aggregate behavior and explicit pending-subtask completion confirmation.
- [ ] 8.3 Adapt project Tasks, Global Tasks, and derived progress queries to Cloud data while preserving global filtering/sorting/expansion and the no-global-create boundary.

## 9. Phase 9 - Kanban, dashboard, and concurrency

- [ ] 9.1 Adapt Project Kanban and Global Kanban to authorized Cloud data while preserving fixed columns, status-only global movement, read-only global details, and pending-subtask warnings.
- [ ] 9.2 Define Cloud-derived dashboard metrics and project progress queries without persisting progress or metric snapshots.
- [ ] 9.3 Add optimistic-locking UX for `expectedVersion` and `RESOURCE_VERSION_CONFLICT`, with focused tests for stale task/status mutations and mixed-project isolation.

## 10. Phase 10 - Groq and BYOK backend migration

- [ ] 10.1 Define the backend AI module and Groq adapter for bounded provider-neutral operations, structured responses, model handling, normalized failures, and provider rate limits.
- [ ] 10.2 Define user-owned AES-256-GCM credential storage with environment master-key handling, write-only HTTP behavior, safe deletion/replacement, and key-redaction tests.
- [ ] 10.3 Adapt planner, subtask generator, priority suggestion, and read-only project summary flows to Cloud AI while preserving human review, atomic accepted batches, and transient-data boundaries.

## 11. Phase 11 - Local-data migration and Cloud backups

- [ ] 11.1 Define the validated, sanitized, idempotent `tagsflow_ai_db_v1` import contract and PostgreSQL transaction boundary.
- [ ] 11.2 Implement focused member/invitation mapping, relationship preservation, capacity resolution, import summaries, explicit cutover confirmation, and local snapshot retention.
- [ ] 11.3 Define encrypted Cloud backup, restore, rollback, retention, and migration-recovery procedures without exporting AI credentials or raw sensitive content.

## 12. Phase 12 - Hardening, observability, and release readiness

- [ ] 12.1 Add focused JUnit 6.1.x, AssertJ, Mockito, PostgreSQL Testcontainers, WireMock, Spring Modulith, security, migration, redaction, and critical E2E coverage.
- [ ] 12.2 Add protected Actuator/Micrometer health and metrics, structured logs, correlation propagation, and OpenTelemetry preparation without secrets or raw AI content.
- [ ] 12.3 Verify backup restore drills, documented measurable RPO/RTO targets, rollback criteria, rate limits, tenant isolation, CSRF, IDOR, and release gates.

## 13. Phase 13 - Deployment and observation

- [ ] 13.1 Define the initial one-region, one-application-instance deployment with same-origin frontend/API delivery and Keycloak on its own authentication origin/subdomain.
- [ ] 13.2 Establish GitHub Actions validation, build, security, migration, deployment, rollback, and post-deploy observation gates using environment-provided secrets.
- [ ] 13.3 Observe the first Cloud release, validate recovery and authorization signals, and record evidence before considering scale, realtime features, or additional regions.

## 14. Cross-phase governance guardrails

- [ ] 14.1 Keep every phase as one or more independently reviewable OpenSpec changes with explicit dependencies, tests, rollback scope, and no unrelated feature expansion.
- [ ] 14.2 Require product-contract and canonical-OpenAPI updates before changing roles, workflows, persistence authority, AI ownership, security boundaries, or public HTTP behavior.
- [ ] 14.3 Keep offline editing, bidirectional synchronization, realtime collaboration, custom workflows, custom roles, billing, attachments, comments/chat, public APIs, autonomous AI mutations, and other explicit exclusions outside the initial Cloud MVP.
