## Context

TagsFlow AI is a completed frontend-only MVP for individual developers, freelancers, technical students, and small technical teams simulated in one browser. Its current canonical OpenSpec specifications and archived frontend changes define the user-facing baseline: projects, tasks, one-level subtasks, checklists, tags, simulated members, dashboard metrics, project and global Kanban, settings, local backups, demo data, and Groq-backed AI workflows with human review boundaries.

The current implementation uses `tagsflow_ai_db_v1` in Local Storage as its business-data source of truth. The Cloud MVP changes that persistence boundary deliberately: after pre-import plan confirmation, a successful transactional import, and a separate post-import Cloud cutover confirmation, PostgreSQL is authoritative, the application is online-first, and the browser keeps only session and presentation state plus any explicitly retained local migration snapshot. Offline editing, bidirectional synchronization, and last-write-wins reconciliation are not part of this design.

This change is a product and architecture definition. It does not create `Jalgoz/tagsflow-ai-backend`, add frontend HTTP code, change the current frontend behavior, add dependencies, or perform a migration. The design exists to give later focused changes a stable target and to preserve the current frontend contracts while identity, persistence, and collaboration move to the Cloud model.

### Source review boundary

The approved TagsFlow AI Backend and Cloud MVP Master Guide was supplied as external approval context rather than as a versioned file in this repository. This definition records only the explicit decisions from that guidance, the approved review feedback, and the current repository sources. It deliberately leaves unconfirmed implementation details—such as endpoint schemas, Keycloak realm names, retention durations, infrastructure sizing, and hosting-vendor selection—to later focused backend definitions rather than inventing behavior here.

The ownership boundary is:

- Root `openspec/` owns the Cloud MVP product contract, user-facing behavior, and component specifications.
- `frontend/` owns frontend implementation and the consumed OpenAPI/client snapshot.
- `backend/` owns backend implementation, canonical OpenAPI, database model and migrations, authentication/session integration, authorization implementation, backend security and operations.

The monorepo migration updates repository ownership while retaining the Cloud architecture. The original `Jalgoz/tagsflow-ai-backend` history is preserved in the primary repository.

The governing hierarchy is: the Cloud MVP product contract defines what is built; the backend technical definition derives from it; canonical OpenAPI defines the HTTP boundary; focused OpenSpec changes define implementation units; and code plus tests demonstrate implementation.

## Goals / Non-Goals

**Goals:**

- Establish one reviewable Cloud MVP contract for product behavior, domain invariants, identity, tenancy, APIs, security, data migration, operations, and quality.
- Preserve the current frontend user-facing behavior wherever the Cloud persistence, identity, or collaboration transition does not require a deliberate change.
- Define a real-user, workspace-scoped authorization model where the combined count of `ACTIVE` memberships and relevant `INVITED`/pending memberships in a workspace MUST NOT exceed 20.
- Define a Spring Boot modular monolith in `backend/` with a lightweight hexagonal architecture inside modules and verified module boundaries.
- Keep domain code independent from Spring, JPA, Jackson, HTTP, Keycloak, Groq, and PostgreSQL.
- Make PostgreSQL relational integrity, workspace-scoped queries, optimistic locking, transactional aggregates, and idempotency explicit.
- Keep AI provider secrets server-side, user-owned, encrypted, write-only over HTTP, and absent from logs, errors, audit data, traces, and backups.
- Define a safe, transactional migration path from the existing local database without requiring offline synchronization or dual-write behavior.
- Give future focused changes an ordered capability roadmap rather than one implementation task for the whole Cloud MVP.

**Non-Goals:**

- Implementing production frontend or backend code, creating `tagsflow-ai-backend`, changing package manifests, or changing the current frontend behavior in this change.
- Designing or implementing offline editing, bidirectional synchronization, WebSockets, realtime collaboration, automatic notifications, or conflict-free replicated data.
- Adding microservices, Kafka, RabbitMQ, Redis, Kubernetes, multi-region deployment, billing, attachments, comments, chat, mentions, a public third-party API, an external search engine, a data warehouse, or heavy analytics.
- Implementing OpenAI or Anthropic adapters in the Cloud MVP.
- Choosing final Keycloak realm names, deployment vendor details, endpoint-by-endpoint OpenAPI schemas, retention durations, or infrastructure sizing beyond the approved initial one-region/one-instance posture.

## Decisions

### 1. Treat this change as the master product contract

The new Cloud capability specifications are the future product source of truth. Existing frontend specifications remain the compatibility baseline and are not rewritten as part of this definition. The Cloud contract explicitly identifies the three intentional model transitions: PostgreSQL replaces Local Storage after migration, real identity replaces a simulated browser user, and workspace memberships/invitations replace local members.

Future changes must be narrow and traceable to this contract. A backend change may not silently introduce product behavior, roles, workflows, or entities that are absent from the contract. A frontend change may not assume an endpoint, authorization rule, or persistence behavior that is absent from the canonical backend OpenAPI and the relevant focused OpenSpec change.

Alternative considered: replace the existing frontend specifications with one rewritten Cloud specification immediately. Rejected because it would erase the completed MVP history, make behavior regressions harder to see, and mix a product transition with implementation work.

### 2. Use same-origin frontend and BFF deployment with Keycloak on a separate authentication origin

The production browser architecture serves the React application and Spring Boot API/BFF from the same application origin. The browser calls REST endpoints under `/api/v1`; the BFF is a confidential OIDC client and keeps provider tokens on the server-side session. Keycloak runs on its own authentication origin or subdomain. Browser authentication is represented by a Secure, HttpOnly session cookie with an appropriate SameSite policy; React never stores access tokens, refresh tokens, or authorization codes. For Phase 4 implementation on our single-instance scale, server-side sessions are planned to use Spring Session JDBC backed by the existing PostgreSQL database (surviving restarts with zero Redis infrastructure and keeping a clean path to >1 instance later). Local development preserves same-origin cookie/CSRF parity by proxying `/api`, `/login`, and `/oauth2` through Vite to Spring Boot rather than weakening cookie policies or opening broad CORS.

The OIDC flow is Authorization Code with PKCE. Keycloak owns passwords, recovery, MFA capabilities, and upstream identity providers. TagsFlow owns application authorization: workspace membership, roles, project assignment, resource access, invitation state, and domain policies. The BFF validates and manages the session, applies SPA CSRF protection (e.g., `CookieCsrfTokenRepository` + `SpaCsrfTokenRequestHandler` with `X-XSRF-TOKEN`) to cookie-authenticated state-changing requests, and forwards only the server-side authorization context required by backend modules.

Alternative considered: a public SPA that stores OIDC access and refresh tokens in browser storage. Rejected because it increases token exposure, makes secret handling a frontend responsibility, and does not provide the approved BFF/session boundary.

Alternative considered: make Keycloak the owner of workspace and project permissions. Rejected because identity lifecycle and application authorization have different ownership and TagsFlow domain rules must remain in the application.

### 3. Build a Java 17 Spring Boot modular monolith first

The future backend lives in `backend/` and uses Java 17, Spring Boot 4.1.x as the target, Spring MVC, Maven Wrapper, PostgreSQL 18.x, Spring Data JPA/Hibernate, and Flyway. Spring Boot 4.0.5 is the fallback only if the compatibility gate below fails. It is a modular monolith. Spring Modulith 2.1.x verifies module boundaries and supports the initial module structure:

- `identity`
- `workspace`
- `project`
- `workitem`
- `catalog`
- `insights`
- `ai`
- `migration`
- `audit`
- `shared`
- `configuration`

Each business module uses lightweight hexagonal boundaries: domain model and rules at the center, application use cases around the domain, inbound adapters for HTTP or scheduled entry points, and outbound ports for persistence, Keycloak integration, Groq transport, clock, and other external concerns. The domain must not import Spring, JPA, Jackson, HTTP, Keycloak, Groq, or PostgreSQL types. `shared` contains only genuinely cross-cutting primitives and must not become a dumping ground for business rules.

Alternative considered: microservices from the first Cloud release. Rejected because the initial scale is small, the domain boundaries are still being validated, and distributed deployment would add operational and consistency costs without product evidence.

### Backend compatibility gate

Phase 2 SHALL verify the approved compatibility target before implementation proceeds:

- Java 17.
- Spring Boot 4.1.x target.
- Spring Boot 4.0.5 fallback only if the compatibility gate fails (allowing coupled compatible minor/patch alignment for Spring Modulith and the JUnit 6 BOM inside the recorded fallback decision).
- Spring Modulith 2.1.x.
- JUnit 6.1.x (or the JUnit 6 version managed by the Spring Boot 4.1.x BOM, recording the exact verified version).
- PostgreSQL 18.x with Flyway PostgreSQL support (`flyway-database-postgresql`).
- Keycloak 26.7.x (minimum `26.7.5`, pinned by exact image tag).
- `springdoc-openapi` 3.0.3 or a compatible 3.x release for Spring Boot 4.1.x and Jackson 3.
- `openapi-generator-maven-plugin` >= 7.20.0 (`useSpringBoot4=true`, `openApiNullable=false`).
- OpenAPI 3.1.

The gate SHALL verify interoperability between Spring Boot, `springdoc-openapi`/Swagger UI, Jackson 3, OpenAPI Generator, Flyway + PostgreSQL 18, Spring Modulith/ArchUnit, and JUnit 6. It SHALL record build, test, generated-contract, serialization, persistence/Flyway, and documentation evidence. No listed version may be silently downgraded or changed. A different version requires evidence of the compatibility failure and a documented decision that updates the backend technical definition before implementation continues.

### 4. Keep API, domain, and persistence models separate

The backend owns the canonical OpenAPI 3.1 contract under `backend/`. HTTP request/response DTOs, domain models, and JPA persistence entities are separate types with explicit mapping. JPA entities are never returned as API DTOs. The frontend consumes a generated or synchronized contract snapshot from `backend/`; the snapshot is not a competing source of truth.

REST is exposed under `/api/v1`. Errors use RFC 9457 Problem Details with stable machine-readable error codes, a `correlationId`, and `fieldErrors` for validation failures. Swagger UI is available for development and staging and is not public by default in production. API evolution is contract-first and must preserve compatibility or be introduced through an explicitly approved version/change.

Alternative considered: expose JPA entities directly to reduce mapping code. Rejected because persistence concerns, lazy-loading behavior, internal fields, and schema changes would leak into the public API.

Alternative considered: define the frontend API shape first and copy it into the backend. Rejected to keep the canonical contract under `backend/` and a synchronized snapshot under `frontend/`.

### 5. Use relational PostgreSQL data with explicit tenant boundaries and optimistic concurrency

Business data is stored in PostgreSQL. Relationships are represented with foreign keys and join tables rather than persisted arrays of IDs. External identifiers are UUIDs. Timestamps are UTC instants; business start and due dates use `DATE`. Every business query and mutation is scoped by the authorized workspace, and project-scoped permissions are applied where the role model requires them.

Mutable aggregates expose a version value. Relevant mutations (including status-only Global Kanban moves and checklist mutations through their parent `Task` or `Subtask` aggregate root) require `expectedVersion`; stale updates return HTTP 409 with `RESOURCE_VERSION_CONFLICT`. Aggregate operations that change a project and its work items, a workspace membership and its assignments, or an accepted AI batch execute transactionally. Batch AI-accepted creation is atomic. Batch creation and local-data imports require `Idempotency-Key`; repeated keys with the same request identity return the original outcome, while conflicting reuse is rejected safely.

Alternative considered: last-write-wins updates without version checks. Rejected because collaborative edits would silently overwrite work and make the online-first experience unpredictable.

Alternative considered: store nested work items or arrays of IDs as JSON documents. Rejected because tenant isolation, foreign-key cleanup, assignment validation, and transactional integrity are clearer and safer in relational tables.

### 6. Model collaboration as workspace memberships and invitations

Users may participate in multiple workspaces. On first application login, the system creates a personal workspace and an OWNER membership. A workspace has OWNER, ADMIN, and MEMBER roles only in the Cloud MVP; custom workspace or project roles are excluded. OWNER and ADMIN manage collaboration within the approved permission model. MEMBER access is limited to assigned projects where applicable.

Workspace membership is distinct from identity. To avoid duplicating assignment relationships, `WorkspaceMembership` is the canonical workspace-scoped collaborator target referenced by project memberships, tasks, and subtasks (`appUserId` may be null while the membership is in `INVITED` state). `WorkspaceInvitation` owns the expiring, single-use invitation lifecycle (invitee email, hashed token — never raw token — expiry, status) linked to that pending membership. Acceptance resolves or links the `AppUser` and activates the membership according to the approved identity flow; it never bypasses workspace authorization. A workspace cannot be left without an OWNER, and the combined count of `ACTIVE` memberships and relevant `INVITED`/pending memberships (defined strictly as active, non-expired, non-revoked, unaccepted `INVITED` memberships/invitations) MUST NOT exceed 20. Mutations affecting workspace membership counts or OWNER invariants serialize per workspace using a PostgreSQL row-level lock (`SELECT ... FOR UPDATE` on the `workspaces` row inside the transaction) so concurrent requests cannot violate the 20-member cap or leave a workspace without an OWNER. Pending memberships may retain imported project/task assignment intent until resolved.

Removing a membership removes the user's project membership and sets assigned tasks and subtasks to unassigned. Deletion or removal is confirmed where the current frontend destructive-action rules require it. Assignment validation requires the assignee to be a workspace member and a member of the relevant project.

Alternative considered: keep local members and attach a user only at login time. Rejected because it cannot safely represent multiple workspaces, invitations before account creation, or server-side authorization.

### 7. Make the Cloud cutover explicit and online-first

Before the pre-import plan is confirmed, no Cloud business-data write occurs and the existing local snapshot remains available to the user. After the plan is confirmed, migration is a one-way transaction into a selected or newly created Cloud workspace, but the local snapshot remains available while the user inspects the result. Only after a separate post-import cutover confirmation is PostgreSQL authoritative and the frontend switches reads and mutations to the authenticated HTTP/BFF path. Local Storage is no longer an active business-data source after cutover and is not dual-written for synchronization.

The frontend may retain a local snapshot as a recovery or migration artifact until the user confirms cutover and the approved retention policy applies, but it must not present stale local data as current Cloud data. Network failure produces a safe error and retry path; it does not create an offline edit queue. No bidirectional sync or conflict reconciliation is required in this MVP.

Alternative considered: run Local Storage and PostgreSQL as concurrent writable sources. Rejected because it would require a synchronization protocol and introduce ambiguity about authoritative data, both explicitly outside the Cloud MVP.

### 8. Preserve the domain and user-facing behavior through adapters and explicit invariants

The Cloud representation preserves the completed frontend behavior: projects contain persisted relationships to tasks; tasks contain zero or more subtasks; subtasks are exactly one level deep; checklist items are ordered text/completed values; tags are reusable at workspace scope; tasks and subtasks have at most one assignee; and progress is derived rather than persisted.

The fixed task workflow remains `backlog`, `todo`, `in_progress`, `blocked`, `review`, and `done`. Project statuses remain `active`, `paused`, and `completed`. Custom workflows remain out of scope. A task without subtasks is 0% unless done, then 100%; a task with subtasks is completed subtasks divided by total subtasks; project progress is the average of top-level task progress. Marking a task done with pending subtasks requires explicit confirmation.

The frontend keeps the existing project/task editing surfaces, shared confirmation and toast patterns, form validation, global task filtering/sorting/expansion, AI review-before-apply behavior, and demo/backup behavior until focused Cloud migration changes explicitly adapt them to the authenticated API. The domain layer remains independent of React and infrastructure, while repository and provider ports allow adapters to change.

Alternative considered: redesign the domain around backend persistence details before the Cloud implementation exists. Rejected because the current behavior and rules should remain stable while adapters and transport change.

### 9. Keep Kanban interaction boundaries explicit

The fixed Kanban configuration remains the source of the six approved columns. Project Kanban is interactive, supports drag and drop, and permits task creation in the active project. Global Kanban aggregates tasks across projects and remains filterable by project. It supports only status-only drag and drop for existing tasks, with the same pending-subtask confirmation when moving to `done`.

Global Kanban task details are read-only. The board does not create tasks, expose full task editing or deletion, mutate members or tags, or provide subtask CRUD. A task detail popup may provide explicit navigation to the existing project/task editing surface. These boundaries apply equally when the data comes from HTTP; a read-only frontend surface must not be used to bypass backend authorization.

Alternative considered: make Global Kanban a full cross-project task editor. Rejected because the approved frontend behavior deliberately keeps cross-project status flow separate from project-scoped task management.

### 10. Keep AI behind a Cloud provider port with user-owned BYOK

Groq is the only functional Cloud MVP provider. Each user supplies their own credential; credentials belong to `AppUser`, not `Workspace`. The browser sends a write-only credential configuration request to the backend and never receives the raw key. The backend encrypts the credential with AES-256-GCM using an environment-provided master key. Decryption occurs only at the provider boundary for an authorized operation.

AI suggestions are untrusted drafts. Project plans and subtasks require validation and human review before a transactional mutation; priority suggestions require explicit human acceptance; project summaries remain read-only. The Cloud provider port receives bounded, domain-friendly input and returns validated provider-neutral DTOs. OpenAI and Anthropic are future adapters only.

Raw prompts, raw responses, credentials, authorization headers, session cookies, access/refresh tokens, authorization codes, and equivalent secrets never appear in logs, Problem Details, audit events, traces, or backups. Operational telemetry records safe metadata such as provider kind, operation type, duration, outcome category, workspace/user pseudonymous identifiers where approved, and correlation ID without content or secret values.

Alternative considered: product-owned AI billing and a workspace-shared API key. Rejected because the approved MVP is user-owned BYOK and workspace data must not implicitly grant access to a product-wide secret.

### 11. Make security a cross-module invariant

Authentication proves the user identity through Keycloak and the server session. Authorization is enforced by TagsFlow application services and repositories. Every project, task, subtask, tag, credential, invitation, import, and audit query is tenant-scoped and checks project membership where applicable. Resource lookup must not reveal whether an inaccessible UUID exists; IDOR prevention is implemented through authorized tenant-scoped queries rather than post-query filtering, returning HTTP `404 RESOURCE_NOT_FOUND` for unknown or out-of-scope workspace/project UUIDs and reserving HTTP `403 FORBIDDEN` for insufficient role permissions within an authorized workspace/project.

Production uses same-origin frontend/API deployment with CSRF protection for cookie-authenticated state changes. Session cookies are Secure and HttpOnly, have a deliberate SameSite policy, and are rotated or invalidated according to session lifecycle events. Input is validated at the HTTP boundary and again at domain/application boundaries where invariants matter. Public errors are safe and stable; internal exception details remain server-side.

Sensitive operations such as login/session actions, invitation creation/acceptance, credential writes/tests, imports, batch AI operations, and expensive report/summary operations have rate-limiting expectations. For the single-instance Cloud MVP (no Redis), rate limiting is implemented via a bounded in-memory limiter (e.g., token-bucket keyed by user/IP behind an application port) evaluated before decrypting BYOK keys or invoking Groq, with an explicit evolution path to shared backing state only when scaling beyond one instance. Audit events cover security and material business actions without secrets or raw AI content. Audit data is itself tenant-scoped, access-controlled, retention-governed, and never used as a secret or prompt archive.

### 12. Use an explicit quality strategy for the future backend

The future backend strategy uses JUnit 6 (`6.1.x` or Spring Boot 4.1.x BOM-managed JUnit 6), AssertJ, and Mockito for unit/application tests (`*Test.java` via Surefire); Testcontainers with PostgreSQL 18.x rather than H2 for persistence and transaction tests (`*IT.java` via Failsafe); and WireMock where external HTTP provider simulation is required. It includes Spring Modulith module-boundary tests, ArchUnit domain-purity tests, persistence/integration tests, authentication/session and authorization tests, IDOR and tenant-isolation tests, optimistic-locking and idempotency tests, migration tests, secret-redaction tests, and focused E2E coverage for login, workspace invitation, project/task editing, Kanban status movement, BYOK AI review, and local-data migration.

The frontend keeps its current tests and adds Cloud-focused contract/client/session coverage in later changes. No production-code test command is required for this definition-only change.

Alternative considered: use H2 for faster backend persistence tests. Rejected because H2 behavior can diverge from PostgreSQL constraints, SQL, locking, and migrations.

### 13. Separate local development from production secret and deployment concerns

Docker Compose provides local PostgreSQL and Keycloak dependencies. Local development may use deterministic seed/demo data that is clearly non-production and follows the same domain/application paths. No production secrets are committed. Configuration is supplied by environment or an approved secret manager, including database credentials, Keycloak client secrets, session settings, encryption master key, rate limits, and telemetry configuration.

Production initially uses one region and one application instance with the frontend/API same-origin deployment and Keycloak on its own authentication origin. Actuator and Micrometer expose operational health/metrics through protected operational surfaces; structured logging and OpenTelemetry preparation provide correlation without sensitive content. GitHub Actions is the direction for build, validation, security checks, migration/release gates, and deploy/rollback orchestration.

Backups and restore procedures must be documented and rehearsed. The backend definition must state target RPO and RTO, encrypted backup handling, restore verification, rollback criteria, and migration rollback procedure before production release. Initial deployment favors simple recoverability over premature horizontal scaling or multi-region complexity.

### 14. Cost and operational constraint

Local development SHALL require no paid licenses. Production SHALL not be assumed to be permanently free. The initial architecture SHALL remain compatible with a low-cost single-region, single-application-instance deployment without selecting a hosting vendor in this change. User-owned BYOK means TagsFlow does not fund AI usage in the initial MVP. Domain registration and transactional email services MAY be optional or deferred. Final hosting-provider selection remains a Phase 13 decision based on cost, backup support, operational limits, and maintainability.

### 15. Keep roadmap items capability-level and independently implementable

The roadmap below is informative planning material. It is not an unchecked implementation task list of this master-definition change. Each phase must be proposed, reviewed, implemented, tested, and committed as one or more coherent focused OpenSpec changes when the relevant future work begins.

### 16. Record the material decision log

The approved alternatives are:

- Modular monolith instead of microservices, to keep initial operations and transactions simple.
- PostgreSQL instead of document persistence, to enforce relational tenant and assignment integrity.
- Keycloak OIDC with a BFF/session instead of SPA token storage, to keep tokens out of React and browser storage.
- Online-first instead of offline synchronization, to avoid an unapproved dual-source conflict model.
- User-owned AI credentials instead of product-owned AI billing, to implement BYOK with user accountability.
- Contract-first OpenAPI, with the canonical contract in the backend and a synchronized frontend snapshot.
- Optimistic locking instead of last-write-wins, to surface stale collaborative edits safely.
- No custom workflows in the initial Cloud MVP, to preserve a fixed and testable status model.

These decisions can be changed only through a later governance decision that updates the Cloud product contract and the affected focused specs.

## Implementation Roadmap

The tentative capability-level roadmap is:

1. Phase 2 - Backend foundation.
2. Phase 3 - OpenAPI, Problem Details, and Swagger.
3. Phase 4 - Identity, BFF, and session.
4. Phase 5 - Workspaces, roles, and invitations.
5. Phase 6 - Projects end to end.
6. Phase 7 - Catalog and assignments.
7. Phase 8 - Tasks, subtasks, and checklist.
8. Phase 9 - Kanban, dashboard, and concurrency.
9. Phase 10 - Groq and BYOK backend migration.
10. Phase 11 - Local-data migration and Cloud backups.
11. Phase 12 - Hardening, observability, and release readiness.
12. Phase 13 - Deployment and observation.

The roadmap does not authorize `/opsx:apply` work in this change. Future implementation phases remain separate from the independently completable master definition.

## Risks / Trade-offs

- [Migration data quality] → Validate the complete local snapshot before writing, report relationship errors safely, sanitize credentials, and keep the local snapshot until the user confirms the result.
- [Identity and invitation edge cases] → Treat AppUser, membership, and invitation as separate state machines with single-use expiry, explicit ownership rules, and focused authorization tests.
- [Tenant isolation defects] → Require workspace-scoped repository methods, authorized aggregate queries, IDOR tests, and negative cross-workspace tests before release.
- [Stale collaborative edits] → Require version values and `expectedVersion` for relevant mutations and return a stable 409 Problem Details error.
- [Cookie-authenticated CSRF exposure] → Use same-origin production architecture, Secure/HttpOnly session cookies, explicit CSRF defenses, and tests for state-changing requests.
- [Secret leakage] → Centralize redaction, prohibit raw prompt/provider content in logs and telemetry, make credentials write-only, and test exports, errors, traces, audit events, and backups.
- [Cloud dependency availability] → Surface safe retryable errors and keep local development MockAIProvider support; do not create offline edits or hidden queues.
- [Small initial scale becoming a constraint] → Enforce the combined `ACTIVE` plus relevant `INVITED`/pending membership count MUST NOT exceed 20 while isolating the policy so later evidence can change it without redesigning all aggregates.
- [Modular monolith boundary erosion] → Use Spring Modulith verification, package visibility, module-level tests, and review rules that prevent `shared` from absorbing domain behavior.
- [Operational under-preparation] → Require Docker Compose parity for local dependencies, deterministic seeds, protected health/metrics, structured logs, telemetry preparation, backup restore drills, and explicit RPO/RTO before release.

## Migration Plan

This change does not execute migration. Future implementation changes SHALL use two explicit user confirmations and the following sequence:

### Pre-import plan confirmation

1. Detect the supported `tagsflow_ai_db_v1` snapshot.
2. Offer or export a local backup before any migration write.
3. Show source counts for projects, tasks, subtasks, members, tags, and settings.
4. Authenticate through Keycloak/BFF and select or create the destination workspace.
5. Resolve local-member mapping to the current user or existing workspace memberships.
6. Resolve remaining members as invitations, omitted members, or unassigned work according to explicit user decisions; do not silently assign another user.
7. Remove AI credentials and other secrets before upload.
8. Have the backend validate version, shape, references, dates, enums, duplicate identities, the combined `ACTIVE` plus relevant `INVITED`/pending membership capacity, and payload size.
9. Present the validated import and mapping plan with counts, unresolved assignments, and safe warnings.
10. Require the user to explicitly confirm the import plan. Canceling before this confirmation SHALL cause no Cloud business-data write.
11. Only after confirmation SHALL the backend execute the import in one transaction and record the source hash/import identity with the required `Idempotency-Key`.

### Post-import Cloud cutover confirmation

12. Reload Cloud data and let the user inspect the imported result.
13. Keep the local snapshot intact and recoverable.
14. Require the user to explicitly confirm Cloud migration/cutover.
15. Only after cutover confirmation SHALL the application stop using `tagsflow_ai_db_v1` as active business data and switch active adapters to the authenticated HTTP path.
16. Apply local snapshot deletion or retention according to the approved recovery policy.

A failed transactional import SHALL roll back the entire import. Canceling or failing the post-import cutover confirmation SHALL keep the local snapshot recoverable and SHALL not mix local and Cloud active data.

## Open Questions

No product-blocking questions remain for this definition. Later focused changes must choose implementation-level values for Keycloak realm/client configuration, exact endpoint schemas in canonical OpenAPI, backup retention and restore schedules, encryption-key rotation procedure, rate-limit numbers, and measurable RPO/RTO targets. Those choices must not change the product, security, ownership, or exclusion decisions recorded here without an explicit contract update.
