## ADDED Requirements

### Requirement: Supported local migration source
The Cloud migration SHALL accept the versioned local database identified as `tagsflow_ai_db_v1` and SHALL treat it as an input snapshot, not as an active Cloud database. The supported source includes projects, tasks, subtasks, members, tags, settings, and their persisted relationships. Derived progress, dashboard metrics, Kanban summaries, raw provider payloads, and AI credentials SHALL not become Cloud business data through migration.

#### Scenario: User starts a supported import
- **WHEN** the user selects a valid `tagsflow_ai_db_v1` local snapshot
- **THEN** the migration identifies the source version and prepares a Cloud import identity
- **THEN** the snapshot is not treated as the active Cloud source until validation, transaction, and user confirmation complete

#### Scenario: Unsupported local version is selected
- **WHEN** the selected file is malformed or has an unsupported database version
- **THEN** the migration rejects it before any Cloud write
- **THEN** the current Cloud data and local snapshot remain unchanged

### Requirement: Validate and sanitize before upload or persistence
The migration SHALL validate the complete snapshot before writing Cloud data. Validation SHALL cover entity shape, required values, supported project/task status and priority values, date ordering, relationship references, one-level subtask depth, checklist item shape, tag references, assignment references, workspace capacity implications, and import size/policy limits.

AI provider credentials and any secret-bearing fields SHALL be sanitized before upload. The migration SHALL strip Groq API keys, future provider secrets, authorization values, cookies, tokens, raw prompts, raw responses, and equivalent secret material. Invalid or ambiguous records SHALL produce safe validation results and SHALL not be partially written.

#### Scenario: Snapshot passes validation
- **WHEN** every source entity and relationship satisfies the supported migration schema
- **THEN** the migration produces a sanitized canonical import payload
- **THEN** no business write occurs before the payload is accepted by the Cloud import boundary

#### Scenario: Snapshot contains a nested subtask
- **WHEN** a local record represents a subtask with another subtask as its parent
- **THEN** validation rejects the unsupported relationship
- **THEN** no project, task, subtask, checklist, tag, or membership record is written

#### Scenario: Snapshot contains an API key
- **WHEN** local settings include a Groq API key or an imported JSON contains a secret-bearing field
- **THEN** sanitization removes the secret before upload and persistence
- **THEN** the user must configure a Cloud BYOK credential through the separate write-only credential flow

### Requirement: Preserve relationships while mapping local entities to Cloud identifiers
The migration SHALL preserve the meaning and ordering of projects, tasks, subtasks, checklist items, tags, dates, statuses, priorities, project membership, assignees, and task/tag relationships. Local identifiers SHALL be mapped to new externally exposed Cloud UUIDs or existing authorized records through an explicit mapping table; relationship mapping SHALL complete before the import is committed.

Projects SHALL retain their task relationships. Tasks SHALL retain their parent project and subtask relationships. Subtasks SHALL retain exactly one parent task. Checklist order and completion state SHALL be preserved. Tags SHALL be deduplicated or mapped according to workspace-scoped normalized uniqueness without silently changing task/tag intent.

#### Scenario: Local task and subtask relationships are imported
- **WHEN** a valid local task has valid subtasks and checklist items
- **THEN** the Cloud import creates the project/task/subtask/checklist relationships in the same semantic structure
- **THEN** subtasks are not promoted to independent Kanban cards or unrelated top-level tasks

#### Scenario: Local tag names collide
- **WHEN** multiple local tags normalize to the same workspace-scoped tag identity
- **THEN** the import maps them to one explicit Cloud tag identity
- **THEN** all affected task/tag relationships remain represented without creating cross-workspace tags

#### Scenario: Derived progress is encountered
- **WHEN** a local snapshot contains a calculated progress or metric value
- **THEN** the migration ignores it as authoritative input
- **THEN** Cloud progress is recalculated from imported tasks and subtasks after commit

### Requirement: Map local members to real or pending workspace memberships
The migration SHALL map local simulated members to the authenticated AppUser, existing workspace memberships, or new expiring invitations according to verified identity and explicit user decisions. It SHALL preserve project membership and task/subtask assignment intent where a real or pending membership can represent it. An unresolved or invalid assignment SHALL become an explicit pending/unassigned outcome and SHALL never be assigned to an arbitrary user.

The migration SHALL respect the workspace role model, OWNER invariant, project-scoped assignment rule, and 20 active/relevant invited membership limit. Pending memberships MAY retain imported project/task assignment intent until the invite is accepted or the user resolves the assignment.

#### Scenario: Local member matches an existing workspace member
- **WHEN** a local member is safely matched to an authorized existing workspace membership
- **THEN** the import reuses that membership
- **THEN** project memberships and task/subtask assignments point to the matched Cloud membership

#### Scenario: Local member has no application account
- **WHEN** a local member has a valid inviteable identity but no AppUser
- **THEN** the import may create a pending single-use invitation/membership representation
- **THEN** imported assignment intent is preserved as pending and does not grant access before acceptance

#### Scenario: Member mapping exceeds capacity
- **WHEN** the resolved active and relevant invited memberships would exceed 20
- **THEN** the import stops before commit with a safe capacity result or requires an explicit user resolution
- **THEN** no partial membership or work-item import becomes active

#### Scenario: Imported member is removed after migration
- **WHEN** a membership is later removed through the approved collaboration flow
- **THEN** project membership is removed
- **THEN** assigned tasks and subtasks become unassigned according to the Cloud rule

### Requirement: Transactional and idempotent import identity
Each local-data import SHALL require `Idempotency-Key` and SHALL record a `LocalDataImport` identity containing source version, stable source hash, destination workspace, initiating user, safe status, and timestamps. An identical retry SHALL return the original outcome without duplicating records. Conflicting reuse of an idempotency identity or source hash SHALL be rejected safely.

The import of a validated payload SHALL be one transactional aggregate operation. Projects, tasks, subtasks, checklist items, tags, membership mappings, and import metadata SHALL either commit together or roll back together. A failed validation, authorization check, capacity check, relationship mapping, or persistence operation SHALL not leave a partially active Cloud import.

#### Scenario: First import succeeds
- **WHEN** a sanitized validated payload is submitted with a new `Idempotency-Key`
- **THEN** the system commits all supported imported relationships and import metadata in one transaction
- **THEN** it returns a safe summary identified by the `LocalDataImport`

#### Scenario: Import is retried
- **WHEN** the same source hash and request identity are submitted again with the same `Idempotency-Key`
- **THEN** the system returns the original import outcome
- **THEN** it creates no duplicate project, task, subtask, checklist, tag, membership, or invitation records

#### Scenario: Import partially fails
- **WHEN** a persistence or invariant check fails after import processing begins
- **THEN** the transaction rolls back all imported business records and import metadata for that attempt
- **THEN** the source snapshot remains available for correction or retry

### Requirement: Confirmed cutover and local snapshot retention
The migration SHALL require explicit user confirmation after a successful import summary before the frontend treats Cloud data as the active source of truth. Until confirmation, the existing local snapshot SHALL remain available. After confirmation, the frontend SHALL use the authenticated Cloud adapter for current reads and writes and SHALL not silently continue editing the local snapshot.

The migration SHALL not require offline editing, local/cloud dual-write, or bidirectional synchronization. If confirmation fails, expires, or is canceled, the local snapshot SHALL remain recoverable and the Cloud import SHALL not be presented as the user's active workspace without a clear retry or resolution path.

#### Scenario: User reviews a successful import
- **WHEN** the Cloud returns a successful import summary
- **THEN** the UI shows the mapped workspace, counts, unresolved assignments, and safe warnings
- **THEN** no cutover occurs while the confirmation decision is pending

#### Scenario: User confirms cutover
- **WHEN** the user explicitly confirms the successful migration
- **THEN** Cloud reads and writes become active for the selected workspace
- **THEN** the local snapshot is retained according to the recovery policy but is no longer presented as current business data

#### Scenario: User cancels or migration confirmation fails
- **WHEN** the user cancels confirmation or the cutover activation fails
- **THEN** current Cloud data is not silently replaced or mixed with local data
- **THEN** the local snapshot remains available for retry and the user receives safe feedback

### Requirement: Migration privacy, audit, and verification boundaries
Migration responses SHALL use safe Problem Details and summaries. They SHALL not return raw file contents, raw validation dumps, credentials, cookies, tokens, authorization codes, raw prompts, raw provider responses, or internal SQL/provider details. A `LocalDataImport` MAY be audited with actor, workspace, source version/hash, counts, outcome, unresolved-reference categories, and correlation ID, but not with the raw payload or secrets.

Future migration implementation SHALL include tests for valid imports, malformed JSON, unsupported versions, invalid entity shapes, broken relationships, nested subtasks, tag collisions, member/invitation mapping, capacity limits, idempotent retries, transaction rollback, credential sanitization, snapshot retention, and cutover confirmation.

#### Scenario: Import validation fails
- **WHEN** a user submits an invalid snapshot
- **THEN** the system returns a safe error with actionable category or field information
- **THEN** it leaves existing Cloud data and the local snapshot unchanged

#### Scenario: Migration audit is written
- **WHEN** a migration starts, succeeds, rolls back, or is canceled
- **THEN** a safe `AuditEvent` or import status records the outcome and correlation information
- **THEN** the event contains no raw snapshot, secret, prompt, response, cookie, token, or authorization code

#### Scenario: Migration tests run
- **WHEN** migration integration tests execute
- **THEN** they use PostgreSQL-compatible persistence and verify transaction, relationship, authorization, idempotency, and sanitization behavior
- **THEN** they do not require a real Groq credential or a production workspace

### Requirement: Migration remains a future focused implementation capability
This change SHALL define the migration contract only. It SHALL not implement upload endpoints, database tables, frontend migration screens, credential transfer, automatic member identity matching, or Cloud cutover code. Those activities SHALL be split into later focused changes under the Cloud roadmap.

#### Scenario: This OpenSpec change is reviewed
- **WHEN** the `define-tagsflow-ai-cloud-mvp` change is applied or archived
- **THEN** no production frontend or backend source is created by this migration capability
- **THEN** the migration contract is available for a later focused implementation proposal

#### Scenario: Migration implementation is proposed later
- **WHEN** a later change implements local-data migration
- **THEN** it references this contract and the canonical backend OpenAPI/database definition
- **THEN** it includes verification and rollback scope without expanding into the entire Cloud MVP
