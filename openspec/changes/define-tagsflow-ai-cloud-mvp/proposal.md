## Why

TagsFlow AI has a completed frontend-only, local-first MVP, but future cloud work needs one approved product and architecture contract instead of independent frontend and backend assumptions. This change defines the online-first collaborative product, its identity and tenancy model, the PostgreSQL-backed persistence transition, and the boundaries that future focused implementation changes must follow.

## What Changes

- Defines the Cloud MVP vision, target users, and the rule that the combined count of `ACTIVE` memberships and relevant `INVITED`/pending memberships in a workspace MUST NOT exceed 20.
- Defines the explicit transition from `tagsflow_ai_db_v1` Local Storage as the active source of truth to PostgreSQL as the business-data source of truth after migration.
- Defines real-user authentication with Keycloak OIDC Authorization Code Flow with PKCE, a Spring Boot BFF/confidential client, and server-side session cookies; React never stores access or refresh tokens.
- Defines workspaces, OWNER/ADMIN/MEMBER roles, project-scoped member access, invitations that may precede an account, membership limits, assignment cleanup, and the invariant that a workspace always has an OWNER.
- Defines the Cloud representation and invariants for AppUser, Workspace, WorkspaceMembership, WorkspaceInvitation, Project, Task, Subtask, ChecklistItem, Tag, AIProviderCredential, LocalDataImport, and AuditEvent.
- Preserves the approved project, task, subtask, checklist, tag, assignment, progress, completion-warning, AI review, and Kanban behavior unless the Cloud persistence, identity, or collaboration model explicitly changes it.
- Defines the separate `Jalgoz/tagsflow-ai-backend` repository direction: Java 17, Spring Boot modular monolith, lightweight hexagonal modules, Spring Modulith, PostgreSQL, Flyway, contract-first OpenAPI 3.1, security, observability, testing, deployment, and operational expectations.
- Defines REST/API governance under `/api/v1`, Problem Details errors, UUIDs, UTC timestamps, workspace-scoped queries, optimistic locking, idempotency, transactional aggregate operations, and the separation of HTTP DTOs, domain models, and persistence models.
- Defines Groq-only Cloud MVP BYOK with user-owned encrypted credentials, write-only secret handling, human review before AI mutation, read-only project summaries, and future-only OpenAI/Anthropic adapters.
- Defines the future transactional migration from `tagsflow_ai_db_v1`, including pre-import plan confirmation, validation, relationship preservation, membership mapping, idempotency, source hashing, post-import cutover confirmation, and retention of the local snapshot until cutover confirmation.
- Defines security, audit, testing, local development, production, backup/restore, release-readiness, repository ownership, a capability-level roadmap, and the material architecture decisions.
- **BREAKING**: after Cloud cutover, Local Storage is no longer the active business-data source of truth; offline editing and bidirectional synchronization are not part of the Cloud MVP.
- **BREAKING**: simulated local members become real workspace memberships and invitations, with application authorization replacing local-only assignment assumptions.
- **BREAKING**: Groq API keys move out of the browser and are stored only as encrypted backend credentials owned by users.
- Does not create `tagsflow-ai-backend`, modify production frontend source, add dependencies, change current user-visible behavior, or archive `define-tagsflow-ai-mvp`.

## Capabilities

### New Capabilities

- `cloud-mvp-contract`: The master Cloud MVP product contract covering vision, online-first transition, identity, workspaces, core domain invariants, frontend compatibility, Kanban boundaries, backend/API architecture, consistency, security, testing, deployment, governance, exclusions, roadmap, and decisions.
- `cloud-ai-byok`: Cloud AI provider and user-owned Groq credential boundaries, encryption, secret redaction, human-review mutation rules, read-only summaries, and future provider adapters.
- `cloud-data-migration`: Transactional migration from `tagsflow_ai_db_v1` into cloud workspaces, including validation, relationship and membership mapping, idempotency, source hashing, confirmation, and local snapshot retention.

### Modified Capabilities

- None. The existing canonical frontend specifications remain the behavior baseline. The new Cloud contract explicitly defines the future persistence, identity, and collaboration transition without rewriting or implementing those frontend capabilities in this change.

## Impact

This definition establishes the contract for future work in `tagsflow-ai` and the not-yet-created `Jalgoz/tagsflow-ai-backend`. It will guide future frontend HTTP/session adapters, backend modules, OpenAPI snapshots, database migrations, authentication/session integration, authorization, AI infrastructure, migration tooling, security controls, tests, deployment, and operations. It introduces no production code, API implementation, backend repository, dependency, or user-visible frontend change now.
