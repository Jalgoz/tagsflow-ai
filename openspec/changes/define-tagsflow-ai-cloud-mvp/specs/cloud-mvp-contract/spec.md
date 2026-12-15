## ADDED Requirements

### Requirement: Cloud MVP product vision and source of truth
TagsFlow AI Cloud MVP SHALL serve individual developers, freelancers, technical students, and small technical teams needing project planning and AI-assisted tracking. Combined `ACTIVE` and active non-expired, non-revoked, unaccepted `INVITED`/pending memberships in a workspace MUST NOT exceed 20, enforced with per-workspace transactional serialization in PostgreSQL.

#### Scenario: A user transitions to Cloud
- **WHEN** a user performs the approved migration from Local Storage
- **THEN** After a pre-import plan confirmation, a successful transactional local-data import, and a separate post-import Cloud cutover confirmation, PostgreSQL SHALL be the business-data source of truth. The application SHALL be online-first; Local Storage SHALL no longer be the active source of truth after cutover, offline editing SHALL be out of scope, and bidirectional synchronization SHALL not be required.

#### Scenario: User belongs to the supported Cloud audience
- **WHEN** an individual developer, freelancer, technical student, or small technical team uses TagsFlow AI
- **THEN** the product provides the approved project, task, collaboration, Kanban, and AI workflows through a Cloud workspace

#### Scenario: Workspace reaches the initial scale limit
- **WHEN** adding an `ACTIVE` membership or relevant `INVITED`/pending membership would make their combined count exceed 20 in a workspace
- **THEN** the system rejects the addition with a safe, stable capacity error
- **THEN** existing memberships and invitations remain unchanged

#### Scenario: Cloud cutover completes
- **WHEN** a valid local-data import is confirmed by the user
- **THEN** PostgreSQL-backed Cloud data becomes authoritative for subsequent reads and writes
- **THEN** the frontend does not present stale Local Storage data as current business data

#### Scenario: Network access is unavailable during an edit
- **WHEN** an online-first Cloud mutation cannot reach the authenticated API
- **THEN** the system shows a safe retryable failure
- **THEN** it does not create an offline edit queue or silently write a competing local version

### Requirement: Identity provider and server-side browser session
The Cloud MVP SHALL use real application users authenticated by Keycloak through OIDC Authorization Code Flow with PKCE. Spring Boot SHALL act as the BFF and confidential client. React SHALL not store access tokens, refresh tokens, or authorization codes.

#### Scenario: Identity and session responsibilities are applied
- **WHEN** a user authenticates and the application establishes a browser session
- **THEN** Browser authentication SHALL be represented to the frontend by a server-side session cookie that is Secure and HttpOnly with an explicitly chosen SameSite policy. Keycloak SHALL own passwords, password recovery, MFA capabilities, and upstream identity providers. TagsFlow SHALL own application authorization.

#### Scenario: User signs in
- **WHEN** an unauthenticated user starts the Cloud sign-in flow
- **THEN** the browser uses the Keycloak OIDC Authorization Code Flow with PKCE
- **THEN** the BFF establishes a server-side session after the authorization code exchange
- **THEN** React receives session state rather than an access or refresh token

#### Scenario: Browser application state is inspected
- **WHEN** React renders or persists browser state after authentication
- **THEN** no access token, refresh token, or authorization code is stored in React state, Local Storage, session storage, or a frontend-managed cookie

#### Scenario: Keycloak owns an identity concern
- **WHEN** a user changes a password, recovers an account, configures MFA, or uses an upstream identity provider
- **THEN** the flow is handled by Keycloak
- **THEN** TagsFlow stores only the application identity reference and allowed profile data needed by its domain

### Requirement: Workspace membership, roles, and invitation lifecycle
Users SHALL be able to participate in multiple workspaces. A first-login user SHALL receive a personal workspace and an OWNER membership. Workspace roles SHALL be exactly `OWNER`, `ADMIN`, and `MEMBER` for the Cloud MVP.

An invitation SHALL be able to exist before the invited person has an AppUser. Invitation links SHALL be single-use and expiring. Pending memberships SHALL be able to preserve imported project/task assignment intent. A workspace SHALL never be left without an OWNER.

#### Scenario: First login creates a personal workspace
- **WHEN** a valid user completes their first application login and has no application workspace membership
- **THEN** the system creates a personal workspace
- **THEN** the user receives an OWNER membership

#### Scenario: User joins multiple workspaces
- **WHEN** an authenticated user accepts or receives access to another workspace
- **THEN** the system keeps the existing memberships and adds a separate membership for the other workspace
- **THEN** authorization is evaluated in the selected workspace context

#### Scenario: Invitation precedes account creation
- **WHEN** an OWNER or ADMIN invites an email address that has no AppUser
- **THEN** the system stores an expiring pending invitation without requiring an application account
- **THEN** accepting the single-use link can resolve the invitation after Keycloak authentication

#### Scenario: Invitation is reused or expired
- **WHEN** an invitation link has already been accepted, revoked, or expired
- **THEN** the system rejects the link without creating a second membership
- **THEN** the response does not reveal unnecessary invitation or user data

#### Scenario: Removing the last OWNER is requested
- **WHEN** a mutation would leave a workspace with no OWNER
- **THEN** the system rejects the mutation
- **THEN** the workspace and its current OWNER membership remain valid

### Requirement: Workspace and project authorization model
TagsFlow SHALL enforce application authorization separately from Keycloak authentication. OWNER and ADMIN SHALL manage collaboration according to the approved workspace permission model. MEMBER access SHALL be restricted to assigned projects where project-scoped access applies.

#### Scenario: A workspace resource is accessed or assigned
- **WHEN** a request reads or mutates a workspace resource or changes an assignee
- **THEN** Projects, tasks, subtasks, tags, invitations, credentials, imports, and audit events SHALL be readable or mutable only through an authorized workspace context. A task or subtask assignee SHALL be a workspace member and a member of the relevant project.

#### Scenario: OWNER or ADMIN manages collaboration
- **WHEN** an authorized OWNER or ADMIN performs an allowed membership, invitation, or project-membership action
- **THEN** the application authorizes it using the selected workspace and role
- **THEN** the action is recorded or rejected according to the collaboration policy without relying on Keycloak role names alone

#### Scenario: MEMBER accesses an unassigned project
- **WHEN** a MEMBER requests a project or work item outside the projects assigned to that membership
- **THEN** the system denies access without returning the resource contents
- **THEN** the denial does not reveal whether an inaccessible identifier exists

#### Scenario: Assignee is outside the project
- **WHEN** a task or subtask mutation selects a user who is not a member of the workspace or relevant project
- **THEN** the system rejects the mutation with a validation or authorization error
- **THEN** the existing assignment remains unchanged

#### Scenario: Membership is removed
- **WHEN** a workspace membership is removed through the approved confirmation flow
- **THEN** the user's project memberships are removed
- **THEN** assigned tasks and subtasks become unassigned

### Requirement: Cloud domain entities and persisted relationships
The Cloud domain SHALL define the following entities with externally exposed UUID identifiers, explicit relationships, and domain/application fields separate from HTTP and persistence representations:

#### Scenario: Cloud entity contracts are defined
- **WHEN** a focused Cloud change defines or persists one of the domain entities
- **THEN** the entity contracts SHALL preserve these definitions:
  - `AppUser`: the TagsFlow application identity linked to a stable Keycloak subject, with allowed profile/display data and lifecycle timestamps; it SHALL not contain passwords or raw provider credentials.
  - `Workspace`: the tenant boundary with name/identity data, lifecycle timestamps, version, and memberships; its membership policy SHALL enforce the OWNER invariant and MUST NOT permit a combined `ACTIVE` plus relevant `INVITED`/pending membership count above 20.
  - `WorkspaceMembership`: the canonical workspace collaborator relationship linking a workspace to an `AppUser` (or a nullable `AppUser` while in `INVITED`/pending state), with role (`OWNER`, `ADMIN`, or `MEMBER`), membership state, timestamps, version, and project/work-item assignment relationships where applicable.
  - `WorkspaceInvitation`: an expiring, single-use invitation lifecycle record associated with a workspace and its pending `WorkspaceMembership`, storing invitee identity, hashed token metadata (raw invitation secrets SHALL never be persisted or exposed in logs), expiry, and lifecycle state.
  - `Project`: workspace-owned project metadata preserving title, description, objective, in-scope content, out-of-scope content, status, start date, due date, version, and persisted project-membership relationships.
  - `Task`: a project-owned work item preserving title, description, in-scope content, out-of-scope content, priority, fixed workflow status, start date, due date, one optional assignee, workspace-scoped tag relationships, ordered checklist items, version, and a persisted project relationship.
  - `Subtask`: a task-owned complete work item preserving task-level task fields, one optional assignee, tags, ordered checklist items, version, and a required parent task relationship with no parent-subtask relationship.
  - `ChecklistItem`: an ordered item belonging to a task or subtask with text and completed state only; it SHALL not contain due date, priority, assignee, workflow status, or other task-like fields.
  - `Tag`: a reusable workspace-scoped catalog entry with a normalized uniqueness rule and display name; a tag assignment SHALL use a relational relationship rather than a copied free-form value.
  - `AIProviderCredential`: a user-owned credential record identifying the provider and encrypted secret material/key version/metadata; the raw secret SHALL never be an API response field.
  - `LocalDataImport`: metadata for a local snapshot import, including workspace, initiator, source version, source hash/import identity, idempotency identity, status, safe summary, and timestamps; it SHALL not be a raw backup or secret archive.
  - `AuditEvent`: a tenant-scoped or security-scoped record of a material actor/action/outcome/target event with timestamp, correlation ID, and safe metadata; it SHALL not contain secrets, raw prompts, raw responses, cookies, tokens, or authorization codes.

#### Scenario: Create a project with tasks
- **WHEN** a valid Cloud project and task set is stored
- **THEN** tasks reference the project through persisted relational relationships
- **THEN** a project query can retrieve its tasks without parsing an array of copied task identifiers

#### Scenario: Create a subtask
- **WHEN** a valid subtask is created
- **THEN** it references exactly one parent task
- **THEN** it has no parent subtask relationship and cannot own a nested subtask

#### Scenario: Persist a checklist item
- **WHEN** a checklist item is created or reordered
- **THEN** only its ordered text and completed state are persisted
- **THEN** task-like fields are rejected

#### Scenario: Expose a credential or audit event
- **WHEN** an API client requests an AI credential or audit event
- **THEN** the response contains only the approved non-secret representation and safe metadata
- **THEN** raw secrets and sensitive AI content are never returned

### Requirement: Preserved domain rules and fixed workflow
The Cloud MVP SHALL preserve the current frontend domain behavior and rules unless this Cloud contract explicitly changes persistence, identity, or collaboration. Project statuses SHALL remain `active`, `paused`, and `completed`. Task and subtask statuses SHALL remain exactly `backlog`, `todo`, `in_progress`, `blocked`, `review`, and `done`. Priorities SHALL remain `low`, `medium`, `high`, and `urgent`. Custom workflows SHALL be outside the Cloud MVP.

#### Scenario: Domain relationships and progress are evaluated
- **WHEN** a Cloud task or project is stored or its progress is displayed
- **THEN** Projects SHALL contain many tasks through persisted relationships. Tasks SHALL contain zero or many subtasks. Subtasks SHALL remain exactly one level deep. Tags SHALL be reusable at workspace scope. Tasks and subtasks SHALL have at most one assignee. Progress SHALL be derived and not persisted: a task without subtasks is 0% unless done, a task with subtasks is completed subtasks divided by total subtasks, and project progress is the average of top-level task progress.

#### Scenario: Calculate task and project progress
- **WHEN** a project contains top-level tasks with and without subtasks
- **THEN** task progress follows the approved task rule
- **THEN** project progress is calculated as the average of top-level task progress
- **THEN** no progress field is stored as authoritative business data

#### Scenario: Complete a task with pending subtasks
- **WHEN** a user or approved AI review flow attempts to mark a task `done` while a subtask is not `done`
- **THEN** the frontend requires explicit confirmation before sending the mutation
- **THEN** the backend enforces valid status, authorization, and explicit confirmation contract semantics (such as requiring an explicit confirmation flag when completing a task with open subtasks) without bypassing the user decision boundary

#### Scenario: Attempt a custom workflow
- **WHEN** a client sends a task status outside the six fixed statuses
- **THEN** the API rejects the value as invalid
- **THEN** no custom workflow column or status is persisted

### Requirement: Frontend behavior compatibility baseline
The Cloud contract SHALL preserve the approved current frontend routes and behavior while replacing the data/session adapters in later focused changes. The baseline routes are `/dashboard`, `/projects`, `/projects/:projectId`, `/tasks`, `/kanban`, `/members`, and `/settings`. Project Detail SHALL retain Overview, Tasks, Kanban, and AI Insights tabs.

#### Scenario: Existing frontend flows are adapted for Cloud
- **WHEN** an existing frontend flow is used or adapted to Cloud
- **THEN** Dashboard metrics and project progress SHALL remain derived from current projects, tasks, and subtasks. Global Tasks SHALL continue to support search, filtering, sorting, existing-task editing, deletion, and subtask expansion, but not global task creation. Members/Tags, Settings, local backup/import, demo onboarding, AI planner, AI subtask generation, AI priority suggestion, and read-only AI project summary behavior SHALL remain aligned with the canonical frontend specifications until a focused Cloud change adapts their persistence or identity boundary.
- **THEN** Destructive actions SHALL use the shared confirmation pattern. Successful create, update, delete, assignment, import, export, status-change, and AI actions SHALL use non-blocking success feedback where applicable. Required fields SHALL show visible markers and validation messages; an entity being edited SHALL not remain actionable underneath its edit surface.

#### Scenario: Existing project workflow is used after Cloud adaptation
- **WHEN** an authenticated user opens Projects or Project Detail through the Cloud data adapter
- **THEN** the current project metadata, lifecycle, tabs, task entry point, Kanban entry point, and AI Insights entry point remain available
- **THEN** the browser does not need to know whether the adapter is backed by PostgreSQL or a transitional local snapshot

#### Scenario: Global Tasks is opened
- **WHEN** a user opens `/tasks`
- **THEN** tasks from authorized projects can be searched, filtered, sorted, edited, deleted, and expanded for compact subtask information
- **THEN** the page does not expose a global task-creation action

#### Scenario: A destructive action succeeds
- **WHEN** an approved project, task, membership, import, or settings mutation completes
- **THEN** the user receives non-blocking success feedback
- **THEN** confirmation dialogs are used only for destructive actions or decisions requiring explicit input

### Requirement: Kanban behavior and read-only global boundaries
The Cloud MVP SHALL preserve the configuration-driven fixed Kanban columns `backlog`, `todo`, `in_progress`, `blocked`, `review`, and `done`. Project Kanban SHALL be interactive, support drag and drop, and allow task creation in the active project. Global Kanban SHALL aggregate authorized tasks across projects and support project filtering.

#### Scenario: A task is inspected or moved on Global Kanban
- **WHEN** the user inspects or moves a task on Global Kanban
- **THEN** Global Kanban SHALL support status-only drag and drop for existing tasks. It SHALL not create tasks, expose full task editing or deletion, mutate member or tag assignments, or provide subtask CRUD. Clicking a global task SHALL open read-only detail with explicit navigation to an existing task editing surface where available. Moving a task to `done` with pending subtasks SHALL require the existing confirmation flow.

#### Scenario: Move a project Kanban task
- **WHEN** a user drags a task to a different configured Project Kanban column
- **THEN** the task status is updated through the authorized application mutation
- **THEN** the task appears in the destination column after the Cloud query is refreshed

#### Scenario: Move a global Kanban task
- **WHEN** a user drags an existing task between configured columns on `/kanban`
- **THEN** only the task status is mutated
- **THEN** the task remains in the authorized project and all other task fields remain unchanged

#### Scenario: Use a forbidden global Kanban control
- **WHEN** a user views Global Kanban
- **THEN** task creation, full editing, deletion, member/tag mutation, and subtask CRUD controls are absent
- **THEN** a task detail popup remains read-only

#### Scenario: Move a task to done with pending subtasks on Global Kanban
- **WHEN** the destination column is `done` and a subtask is not `done`
- **THEN** the confirmation is shown before the status mutation
- **THEN** canceling sends no mutation and confirming sends only the intended status change

### Requirement: Backend component and modular architecture
The Cloud MVP backend definition SHALL target `backend/` in `Jalgoz/tagsflow-ai` using Java 17, Spring Boot, Spring MVC, PostgreSQL, Spring Data JPA/Hibernate, Flyway, Maven Wrapper, and a modular monolith architecture. Lightweight hexagonal architecture SHALL be used inside each module and Spring Modulith SHALL verify module boundaries.

#### Scenario: Software modules are established
- **WHEN** the backend foundation lays out its initial modules
- **THEN** The initial modules SHALL be `identity`, `workspace`, `project`, `workitem`, `catalog`, `insights`, `ai`, `migration`, `audit`, `shared`, and `configuration`. The domain SHALL not depend on Spring, JPA, Jackson, HTTP, Keycloak, Groq, or PostgreSQL.

#### Scenario: Backend module is inspected
- **WHEN** a future backend implementation is reviewed
- **THEN** the named modules and their dependency direction are visible
- **THEN** Spring Modulith boundary verification can detect forbidden module access

#### Scenario: Domain code is compiled independently
- **WHEN** a domain rule or entity is tested without infrastructure
- **THEN** it does not require Spring, JPA, Jackson, HTTP, Keycloak, Groq, PostgreSQL, or a browser runtime

#### Scenario: Frontend and backend ownership is reviewed
- **WHEN** a Cloud implementation change is proposed
- **THEN** product behavior remains in root OpenSpec and frontend source in `frontend/`
- **THEN** backend architecture is specified in root OpenSpec and backend source lives in `backend/`

### Requirement: Contract-first REST API governance
The Cloud API SHALL be REST under `/api/v1` and SHALL use OpenAPI 3.1 contract-first governance. The canonical OpenAPI contract SHALL live under `backend/`. The frontend SHALL consume a generated or synchronized contract snapshot.

#### Scenario: The HTTP interface is exposed
- **WHEN** the backend publishes its HTTP contract, docs, or errors
- **THEN** HTTP request/response DTOs, domain models, and persistence models SHALL remain separate. JPA entities SHALL never be exposed as API DTOs. Swagger UI SHALL be available for development/staging and SHALL not be public by default in production. Errors SHALL use RFC 9457 Problem Details with stable machine-readable error codes, `correlationId`, and `fieldErrors` for validation failures.

#### Scenario: Frontend calls a Cloud operation
- **WHEN** the adapted frontend invokes a supported Cloud operation
- **THEN** it uses a `/api/v1` endpoint represented by the synchronized OpenAPI snapshot
- **THEN** it does not serialize or depend on a JPA entity shape

#### Scenario: Request validation fails
- **WHEN** an API request contains invalid fields
- **THEN** the response uses Problem Details with a stable validation error code
- **THEN** `fieldErrors` identifies field-level failures and `correlationId` is available for support correlation

#### Scenario: Production API documentation is exposed
- **WHEN** the application runs in production
- **THEN** Swagger UI is protected or disabled by default
- **THEN** the public API surface remains the canonical REST contract rather than an undocumented entity projection

### Requirement: Relational consistency, tenancy, and concurrency
Cloud business records SHALL use UUID identifiers externally, UTC timestamps, and `DATE` for business start and due dates. Relationships SHALL use relational foreign keys and join tables instead of persisted arrays of IDs. All reads and writes SHALL be workspace-scoped, and project-scoped policies SHALL be applied before returning or mutating resources.

#### Scenario: A versioned mutation or batch is processed
- **WHEN** the API handles a relevant versioned mutation, batch, or import
- **THEN** Relevant mutable operations (including Global Kanban status moves and checklist updates through their parent `Task` or `Subtask` aggregate root) SHALL use optimistic locking with a version value and require `expectedVersion`. A stale mutation SHALL return HTTP 409 with `RESOURCE_VERSION_CONFLICT`. Aggregate operations SHALL be transactional. Batch AI-accepted creation SHALL be atomic. Batch creation and local-data imports SHALL require `Idempotency-Key`.

#### Scenario: Stale task update arrives
- **WHEN** a task update contains an `expectedVersion` older than the persisted version
- **THEN** the server rejects the mutation with 409 `RESOURCE_VERSION_CONFLICT`
- **THEN** the persisted task remains unchanged

#### Scenario: Cross-workspace UUID is submitted
- **WHEN** a request uses a valid UUID belonging to another workspace
- **THEN** the workspace-scoped query does not return or mutate that record
- **THEN** the response is a safe authorization or not-found outcome without cross-tenant details

#### Scenario: Accepted AI batch partially fails
- **WHEN** one item in a confirmed AI-accepted batch cannot be created
- **THEN** the transaction rolls back the entire batch
- **THEN** no partial set of AI-created tasks or subtasks is visible

#### Scenario: Idempotent import is retried
- **WHEN** a local-data import is retried with the same idempotency identity and source request
- **THEN** the server returns the original import outcome without duplicating records
- **THEN** conflicting reuse of the idempotency identity is rejected safely

### Requirement: Security, privacy, and audit boundaries
The Cloud MVP SHALL separate Keycloak authentication from TagsFlow application authorization. Resource isolation SHALL be enforced with tenant-scoped queries and project membership checks to prevent IDOR. Production SHALL use same-origin frontend/API deployment, CSRF protection for cookie-authenticated state changes, and a Secure/HttpOnly session cookie. Input SHALL be validated at the API boundary and domain/application invariants SHALL be enforced before persistence.

#### Scenario: Sensitive operations are handled
- **WHEN** the API handles errors, sensitive operations, or security events
- **THEN** Public errors SHALL be safe and shall not expose stack traces, SQL, provider payloads, credentials, cookies, tokens, authorization codes, raw prompts, or raw responses. Sensitive and expensive operations SHALL have rate-limiting expectations, including session actions, invitations, credential writes/tests, imports, and AI operations. Security and material business actions SHALL be represented by safe audit events; audit data SHALL not become a secret, prompt, response, or token archive.

#### Scenario: Cookie-authenticated state change is submitted
- **WHEN** the browser sends a state-changing request using the session cookie
- **THEN** the BFF/API validates the approved CSRF defense
- **THEN** a missing or invalid CSRF proof prevents the mutation

#### Scenario: Unauthorized resource identifier is requested
- **WHEN** a user requests a resource UUID outside the authorized workspace/project scope
- **THEN** the server denies the request through an authorized tenant-scoped query returning HTTP `404 RESOURCE_NOT_FOUND` (reserving HTTP `403 FORBIDDEN` only for insufficient role permissions inside an authorized workspace/project)
- **THEN** the response does not disclose the resource's private fields or existence unnecessarily

#### Scenario: Sensitive operation is rate-limited
- **WHEN** a client exceeds the configured rate for invitation, import, credential, session, or AI operations
- **THEN** the server applies the safe rate-limit response
- **THEN** no secret or raw provider content is included in the response or logs

#### Scenario: Audit event is created
- **WHEN** a material authorization, membership, import, credential, or business mutation occurs
- **THEN** an audit event records safe actor/action/outcome/target metadata and correlation information
- **THEN** it excludes keys, raw prompts, raw responses, cookies, tokens, and authorization codes

### Requirement: Backend testing and quality strategy
Future backend implementation SHALL use JUnit 6 (`6.1.x` or the Spring Boot 4.1.x BOM-managed JUnit 6 version), AssertJ, and Mockito for focused unit/application tests (`*Test.java` via Surefire). Persistence and transaction tests SHALL use Testcontainers with PostgreSQL 18.x rather than H2 (`*IT.java` via Failsafe). WireMock SHALL be used where external HTTP provider simulation is required.

#### Scenario: Cloud coverage is planned
- **WHEN** the team defines the backend quality strategy
- **THEN** The quality strategy SHALL include Spring Modulith module-boundary tests, persistence/integration tests, authentication/session tests, workspace/project authorization and IDOR tests, optimistic-locking and idempotency tests, migration tests, secret-redaction tests, and focused E2E coverage for critical Cloud workflows.

#### Scenario: Persistence tests run
- **WHEN** backend persistence and transaction tests execute
- **THEN** they run against a PostgreSQL Testcontainer or equivalent PostgreSQL integration environment
- **THEN** H2 is not used as the compatibility substitute for Cloud persistence behavior

#### Scenario: Provider HTTP simulation is required
- **WHEN** an external Keycloak or Groq HTTP boundary needs deterministic simulation
- **THEN** the test uses WireMock or an equivalent isolated HTTP stub
- **THEN** the test does not require a real credential or production provider

#### Scenario: Critical Cloud workflow is verified
- **WHEN** release-readiness tests run
- **THEN** they cover login/session, invitation, project/task authorization, status-only Kanban movement, BYOK AI review, concurrency, and local-data migration paths

### Requirement: Development, deployment, and recovery posture
Local development SHALL use Docker Compose for PostgreSQL and Keycloak dependencies. Local demo/seed data SHALL be deterministic, clearly non-production, and created through normal application paths. Production secrets SHALL never be committed; configuration SHALL be supplied by the environment or an approved secret manager.

#### Scenario: Cloud deployment and recovery are prepared
- **WHEN** the team prepares the initial production release
- **THEN** Production SHALL initially use one region and one application instance, with the frontend/API on the same application origin and Keycloak on its own authentication origin/subdomain. Actuator, Micrometer, structured logging, and OpenTelemetry preparation SHALL support safe operation without sensitive content. GitHub Actions SHALL be the direction for validation, build, security, migration/release gates, and deployment orchestration.
- **THEN** Backups SHALL be encrypted and restore procedures SHALL be documented and tested. Before production release, the backend operational definition SHALL publish measurable RPO and RTO targets, verify them in restore drills, define rollback criteria, and document application/database migration rollback behavior. The initial posture SHALL not assume multi-region failover.

#### Scenario: Developer starts local dependencies
- **WHEN** a developer starts the approved local environment
- **THEN** Docker Compose can provide PostgreSQL and Keycloak with deterministic configuration and non-production data
- **THEN** no production secret is required from the repository

#### Scenario: Backup restore is rehearsed
- **WHEN** a backup restore drill is performed
- **THEN** the restored database is verified against the documented integrity checks and RPO/RTO targets
- **THEN** the drill does not expose credentials or raw AI content

#### Scenario: Release rollback is required
- **WHEN** a release or database migration fails its release gate
- **THEN** the deployment follows a documented rollback decision and keeps the previous known-good application/data path recoverable
- **THEN** a partial migration is not treated as a successful Cloud cutover

### Requirement: Component ownership and implementation governance
The Cloud MVP SHALL preserve the following ownership of truth:

#### Scenario: Implementation decisions are reviewed
- **WHEN** a team proposes a change to the Cloud system
- **THEN** the proposed change SHALL respect these component responsibilities:
  - Root `openspec/`: master Cloud MVP product contract, user-facing behavior, and focused frontend and backend specifications.
  - `frontend/`: frontend implementation and consumed OpenAPI/client snapshot.
  - `backend/`: backend implementation, canonical OpenAPI, database model and migrations, authentication/session integration, authorization, security, and operations.
- **THEN** The hierarchy SHALL be: Cloud MVP product contract; backend technical definition; canonical OpenAPI HTTP boundary; focused OpenSpec implementation changes; code and tests as implementation evidence. This definition SHALL not create the backend repository, archive `define-tagsflow-ai-mvp`, modify frontend production source, add dependencies, or introduce one implementation task for the complete Cloud MVP.

#### Scenario: Frontend and backend ownership conflict is reviewed
- **WHEN** a future change proposes a product behavior, API contract, or backend technical decision
- **THEN** the proposal is evaluated against the ownership hierarchy
- **THEN** product behavior stays in the root specification and the backend remains the source of the HTTP contract

#### Scenario: Cloud roadmap is implemented
- **WHEN** a future phase is started
- **THEN** it is split into one or more focused OpenSpec changes with reviewable scope, tests, and rollback boundaries
- **THEN** no single task claims to implement the entire Cloud MVP

### Requirement: Capability-level implementation roadmap
The Cloud MVP roadmap SHALL be represented as capability-level phases in this order:

#### Scenario: The Cloud roadmap is ordered
- **WHEN** the team plans focused Cloud changes
- **THEN** the roadmap SHALL preserve this sequence:
  1. Phase 2 - Backend foundation.
  2. Phase 3 - OpenAPI, Problem Details and Swagger.
  3. Phase 4 - Identity, BFF and session.
  4. Phase 5 - Workspaces, roles and invitations.
  5. Phase 6 - Projects end to end.
  6. Phase 7 - Catalog and assignments.
  7. Phase 8 - Tasks, subtasks and checklist.
  8. Phase 9 - Kanban, dashboard and concurrency.
  9. Phase 10 - Groq and BYOK backend migration.
  10. Phase 11 - Local-data migration and Cloud backups.
  11. Phase 12 - Hardening, observability and release readiness.
  12. Phase 13 - Deployment and observation.

#### Scenario: Roadmap phase is proposed
- **WHEN** a team proposes work for one roadmap phase
- **THEN** the proposal identifies the capability boundary, dependent contract, verification, and rollback scope
- **THEN** the proposal does not expand into unrelated later phases

#### Scenario: Roadmap reaches deployment
- **WHEN** the project reaches Phase 13
- **THEN** deployment and observation are evaluated only after identity, authorization, data, AI, migration, security, backups, and release-readiness gates are satisfied

### Requirement: Explicit Cloud MVP exclusions and material decisions
The Cloud MVP SHALL follow its approved exclusions and material architecture decisions.

#### Scenario: MVP scope and material decisions are evaluated
- **WHEN** a proposed change is reviewed against the Cloud MVP
- **THEN** The Cloud MVP SHALL exclude offline editing, bidirectional synchronization, WebSockets, realtime collaboration, microservices, Kafka, RabbitMQ, Redis unless future evidence requires it, Kubernetes, multi-region architecture, custom workspace/project roles, custom workflows, billing and subscriptions, attachments, comments, chat, mentions, automatic notifications, a public third-party API, autonomous AI mutations, initial OpenAI or Anthropic implementation, external search, and a data warehouse or heavy analytics.
- **THEN** The material decisions SHALL remain: modular monolith instead of microservices; PostgreSQL instead of document persistence; Keycloak OIDC/BFF session instead of SPA token storage; online-first instead of offline synchronization; user-owned AI credentials instead of product-owned AI billing; contract-first OpenAPI; optimistic locking instead of last-write-wins; and no custom workflows in the initial Cloud MVP.

#### Scenario: Out-of-scope feature is proposed
- **WHEN** a future implementation proposal requests an excluded feature
- **THEN** the proposal is rejected or requires an explicit later governance decision that updates this Cloud contract
- **THEN** the feature is not smuggled into a focused Cloud MVP phase

#### Scenario: Material architecture decision changes
- **WHEN** a team wants to change one of the recorded persistence, identity, concurrency, workflow, AI ownership, or deployment decisions
- **THEN** the Cloud product contract and affected focused specs are updated before implementation
- **THEN** the old and new alternatives and migration impact are recorded
