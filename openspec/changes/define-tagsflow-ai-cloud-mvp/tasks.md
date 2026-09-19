These tasks belong only to the `define-tagsflow-ai-cloud-mvp` master-definition change. They describe the work required to complete and review the definition; they do not implement Phases 2-13 and they are not a substitute for future focused implementation changes.

## 1. Source review

- [x] 1.1 Review `AGENTS.md`, `openspec/config.yaml`, the current canonical frontend specifications, the existing `define-tagsflow-ai-mvp` definition, and relevant archived frontend changes.
- [x] 1.2 Review the approved Backend and Cloud MVP guidance available for this definition and record any source limitation without inventing implementation behavior.
- [x] 1.3 Confirm that the current frontend behavior, canonical specs, existing MVP definition, unrelated working-tree changes, and explicit exclusions remain preserved.

## 2. Cloud product contract

- [x] 2.1 Define the Cloud MVP vision, target users, online-first transition, PostgreSQL source of truth, Local Storage cutover boundary, and offline/synchronization exclusions.
- [x] 2.2 Define the unambiguous workspace capacity rule: the combined count of `ACTIVE` and relevant `INVITED`/pending memberships MUST NOT exceed 20.
- [x] 2.3 Define Keycloak OIDC Authorization Code Flow with PKCE, the Spring Boot BFF/confidential-client boundary, server-side session cookie, and authentication versus application authorization ownership.
- [x] 2.4 Define workspaces, OWNER/ADMIN/MEMBER roles, invitations, pending memberships, project-scoped access, assignment cleanup, and the invariant that a workspace always has an OWNER.

## 3. Domain and frontend compatibility

- [x] 3.1 Define the Cloud representation and invariants for AppUser, Workspace, WorkspaceMembership, WorkspaceInvitation, Project, Task, Subtask, ChecklistItem, Tag, AIProviderCredential, LocalDataImport, and AuditEvent.
- [x] 3.2 Record preserved project, task, subtask, checklist, tag, assignment, progress, completion-warning, fixed-status, and Kanban behavior against the canonical frontend contract.
- [x] 3.3 Confirm that Project Kanban remains interactive and that Global Kanban remains status-only with read-only details and no create/full-edit/delete/member-tag/subtask CRUD controls.

## 4. Backend, API, and security definition

- [x] 4.1 Define the separate backend repository ownership, Java 17 Spring Boot modular monolith, lightweight hexagonal boundaries, Spring Modulith modules, PostgreSQL/JPA/Flyway stack, and domain dependency restrictions.
- [x] 4.2 Define REST `/api/v1`, OpenAPI 3.1 ownership, synchronized frontend snapshot, DTO/domain/persistence separation, Problem Details, error codes, correlation IDs, and field errors.
- [x] 4.3 Define UUID/UTC/DATE conventions, workspace-scoped queries, foreign-key relationships, optimistic locking, `expectedVersion`, `RESOURCE_VERSION_CONFLICT`, transactions, and idempotency requirements.
- [x] 4.4 Define CSRF, same-origin deployment, Secure/HttpOnly session cookies, input validation, secret handling, IDOR prevention, safe errors, rate limits, and security/audit boundaries.

## 5. Compatibility and operational gates

- [x] 5.1 Record the approved backend compatibility gate: Java 17, Spring Boot 4.1.x target, Spring Boot 4.0.5 fallback only if the gate fails, Spring Modulith 2.1.x, JUnit 6.1.2, PostgreSQL 18.x, Keycloak 26.7.x, springdoc-openapi 3.0.3 or compatible patch, and OpenAPI 3.1.
- [x] 5.2 Define Phase 2 compatibility verification for Spring Boot, springdoc/Swagger UI, Jackson 3, OpenAPI Generator, and JUnit 6.1.2 without silently changing versions.
- [x] 5.3 Record development, production, Docker Compose, deterministic seed, environment configuration, GitHub Actions, observability, backups, restore, rollback, RPO/RTO, one-region/one-instance, and low-cost deployment constraints.
- [x] 5.4 Record that local development requires no paid licenses, production is not assumed permanently free, BYOK avoids TagsFlow-funded AI usage, domain/email may be deferred, and hosting selection remains a Phase 13 decision without selecting a vendor.

## 6. AI/BYOK and migration boundaries

- [x] 6.1 Define Groq-only functional Cloud AI, user-owned AES-256-GCM credentials, write-only HTTP behavior, secret redaction, human review before mutation, atomic accepted batches, read-only summaries, and future-only OpenAI/Anthropic adapters.
- [x] 6.2 Define the pre-import migration plan confirmation: snapshot detection, local backup, source counts, workspace selection, member resolution, secret removal, backend preflight validation, mapping plan, and no-write cancellation behavior.
- [x] 6.3 Define the post-import cutover confirmation: Cloud reload/inspection, intact local snapshot, explicit cutover, authenticated HTTP adapter activation, and approved snapshot retention/deletion.
- [x] 6.4 Define transactional rollback, source hashing/import identity, `Idempotency-Key`, relationship preservation, membership/invitation mapping, capacity validation, and safe migration audit data.

## 7. Roadmap, decisions, and exclusions

- [x] 7.1 Record the Phase 2-13 capability roadmap in `design.md` under `Implementation Roadmap` as informative planning material, not executable tasks of this change.
- [x] 7.2 Record material decisions and alternatives: modular monolith, PostgreSQL, Keycloak+BFF session, online-first, user-owned BYOK, contract-first OpenAPI, optimistic locking, and no custom workflows.
- [x] 7.3 Record explicit Cloud MVP exclusions and repository ownership/governance without creating `tagsflow-ai-backend` or archiving `define-tagsflow-ai-mvp`.

## 8. Validation and final scope review

- [x] 8.1 Run `openspec status --change "define-tagsflow-ai-cloud-mvp"` and confirm all required artifacts are complete.
- [x] 8.2 Run `openspec validate --all --strict` and resolve any artifact or schema errors.
- [x] 8.3 Review the final diff and verify that only the intended OpenSpec artifacts changed, with no `src/`, `package.json`, dependency, backend, or production implementation changes.
