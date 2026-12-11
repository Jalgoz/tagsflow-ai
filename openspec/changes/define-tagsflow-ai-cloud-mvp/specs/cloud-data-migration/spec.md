## ADDED Requirements

### Requirement: Supported local migration source
The Cloud migration SHALL accept the versioned local database identified as `tagsflow_ai_db_v1` and SHALL treat it as an input snapshot, not as an active Cloud database. The supported source includes projects, tasks, subtasks, members, tags, settings, and their persisted relationships. Derived progress, dashboard metrics, Kanban summaries, raw provider payloads, and AI credentials SHALL not become Cloud business data through migration.

#### Scenario: User starts a supported import
- **WHEN** the user selects a valid `tagsflow_ai_db_v1` local snapshot
- **THEN** the migration identifies the source version and prepares a non-writing preflight
- **THEN** the snapshot is not treated as the active Cloud source until the import plan and later cutover confirmations complete

#### Scenario: Unsupported local version is selected
- **WHEN** the selected file is malformed or has an unsupported database version
- **THEN** the migration rejects it before any Cloud business-data write
- **THEN** the current Cloud data and local snapshot remain unchanged

### Requirement: Pre-import plan and confirmation sequence
Migration SHALL distinguish the user's pre-import plan confirmation from the later Cloud cutover confirmation.

#### Scenario: Pre-import preparation begins
- **WHEN** a user chooses to prepare a Cloud import
- **THEN** The migration SHALL distinguish a pre-import plan confirmation from a post-import Cloud cutover confirmation. Before the first confirmation, the user-facing flow SHALL: detect the legacy `tagsflow_ai_db_v1` snapshot; offer or export a local backup; show source counts; select or create the destination workspace; resolve local-member mapping; resolve remaining members as invitations, omitted members, or unassigned work according to explicit user decisions; remove AI credentials and other secrets before upload; have the backend validate the source; and present the validated import/mapping plan.
- **THEN** The backend MAY receive a sanitized payload for non-writing preflight validation. It SHALL NOT create Cloud business data, membership records, invitations, or `LocalDataImport` execution records before the user explicitly confirms the import plan.

#### Scenario: User reviews a pre-import plan
- **WHEN** the sanitized preflight has completed
- **THEN** the UI shows source counts, destination workspace, member mappings, invitation/omission/unassigned decisions, validation results, capacity result, and safe warnings
- **THEN** the UI presents an explicit import-plan confirmation action

#### Scenario: User cancels before import-plan confirmation
- **WHEN** the user cancels or closes the pre-import plan before confirming it
- **THEN** no Cloud business-data write occurs
- **THEN** no project, task, subtask, checklist, tag, membership, invitation, or active import record is created
- **THEN** the local snapshot and any offered local backup remain available

#### Scenario: User confirms the import plan
- **WHEN** the user explicitly confirms the validated import/mapping plan
- **THEN** the backend may execute the transactional import using the confirmed decisions
- **THEN** the flow proceeds to the required idempotency and transaction boundary

### Requirement: Validate and sanitize before upload or persistence
The migration SHALL validate the complete snapshot before any Cloud business-data write and sanitize secrets before upload.

#### Scenario: A snapshot is prepared for import
- **WHEN** the frontend prepares a snapshot and the backend validates the preflight payload
- **THEN** The migration SHALL validate the complete snapshot before any Cloud business-data write. Validation SHALL cover source version, entity shape, required values, references, supported project/task status and priority enums, date ordering, one-level subtask depth, checklist item shape, tag references, assignment references, duplicate source identities, duplicate normalized tags, and the rule that the combined count of `ACTIVE` and relevant `INVITED`/pending memberships MUST NOT exceed 20, plus payload size limits.
- **THEN** AI provider credentials and any secret-bearing fields SHALL be sanitized before upload. The migration SHALL strip Groq API keys, future provider secrets, authorization values, cookies, tokens, raw prompts, raw responses, and equivalent secret material. Invalid or ambiguous records SHALL produce safe validation results and SHALL not be partially written.

#### Scenario: Snapshot passes validation
- **WHEN** every source entity, mapping decision, relationship, enum, date, duplicate check, capacity check, and size check satisfies the supported migration contract
- **THEN** the migration produces a sanitized canonical import plan
- **THEN** no Cloud business-data write occurs before the pre-import confirmation

#### Scenario: Snapshot contains an invalid relationship
- **WHEN** a source record references a missing project, task, tag, member, or a nested subtask
- **THEN** preflight validation rejects or requests an explicit resolution before the plan can be confirmed
- **THEN** no partial Cloud import is created

#### Scenario: Snapshot contains an API key
- **WHEN** local settings include a Groq API key or an imported JSON contains a secret-bearing field
- **THEN** sanitization removes the secret before upload and persistence
- **THEN** the user must configure a Cloud BYOK credential through the separate write-only credential flow

#### Scenario: Membership capacity would be exceeded
- **WHEN** the resolved combined count of `ACTIVE` and relevant `INVITED`/pending memberships would exceed 20
- **THEN** preflight blocks the import or requires explicit user decisions that reduce the combined count to 20 or fewer
- **THEN** no import plan is eligible for confirmation until the capacity issue is resolved

### Requirement: Preserve relationships and resolve local members explicitly
The migration SHALL preserve the meaning and ordering of projects, tasks, subtasks, checklist items, tags, dates, statuses, priorities, project membership, assignees, and task/tag relationships. Local identifiers SHALL be mapped to new externally exposed Cloud UUIDs or existing authorized records through an explicit mapping table; relationship mapping SHALL complete before the import is committed.

#### Scenario: Local members are mapped
- **WHEN** the import resolves the local member catalog and its assignments
- **THEN** Local simulated members SHALL be mapped to the authenticated AppUser, existing workspace memberships, new expiring invitations, omitted members, or unassigned work only through explicit user-visible decisions. Pending memberships MAY preserve imported project/task assignment intent, but they SHALL not grant access before invitation acceptance. An unresolved or invalid assignment SHALL never be assigned to an arbitrary user.

#### Scenario: Local task and subtask relationships are imported
- **WHEN** a valid local task has valid subtasks and checklist items
- **THEN** the Cloud import creates the project/task/subtask/checklist relationships in the same semantic structure
- **THEN** subtasks are not promoted to independent Kanban cards or unrelated top-level tasks

#### Scenario: Local tag names collide
- **WHEN** multiple local tags normalize to the same workspace-scoped tag identity
- **THEN** the plan presents an explicit deduplication/mapping result
- **THEN** all affected task/tag relationships remain represented without creating cross-workspace tags

#### Scenario: Local member has no application account
- **WHEN** a local member has a valid inviteable identity but no AppUser
- **THEN** the user can explicitly choose an invitation/pending membership, omission, or unassigned outcome
- **THEN** the selected outcome appears in the import plan before confirmation

#### Scenario: Membership is removed after migration
- **WHEN** a membership is later removed through the approved collaboration flow
- **THEN** project membership is removed
- **THEN** assigned tasks and subtasks become unassigned according to the Cloud rule

### Requirement: Confirmed transactional and idempotent import execution
Only after the pre-import plan confirmation SHALL the backend execute the validated import. The execution SHALL require `Idempotency-Key` and SHALL record a `LocalDataImport` identity containing source version, stable source hash, destination workspace, initiating user, safe status, and timestamps as part of the import transaction.

#### Scenario: The confirmed import completes or fails
- **WHEN** the backend executes a confirmed import
- **THEN** Projects, tasks, subtasks, checklist items, tags, membership mappings, invitations selected by the user, and import metadata SHALL either commit together or roll back together. A failed validation, authorization check, capacity check, relationship mapping, duplicate check, or persistence operation SHALL roll back the entire import and SHALL not leave a partially active Cloud import.

#### Scenario: Confirmed import succeeds
- **WHEN** the user has confirmed the validated plan and submits a new `Idempotency-Key`
- **THEN** the system records the source hash/import identity and commits all supported imported relationships in one transaction
- **THEN** it returns a safe import summary for post-import inspection

#### Scenario: Import is retried
- **WHEN** the same source hash and request identity are submitted again with the same `Idempotency-Key`
- **THEN** the system returns the original import outcome
- **THEN** it creates no duplicate project, task, subtask, checklist, tag, membership, invitation, or import records

#### Scenario: Import partially fails
- **WHEN** a persistence or invariant check fails after transactional import execution begins
- **THEN** the transaction rolls back the entire import, including `LocalDataImport` execution metadata
- **THEN** the source snapshot remains available for correction or retry

### Requirement: Post-import cutover confirmation and local snapshot retention
After a successful transactional import, the frontend SHALL reload Cloud data and let the user inspect the imported result. The local snapshot SHALL remain intact and recoverable while the result is inspected. The user SHALL explicitly confirm Cloud migration/cutover as a separate decision.

#### Scenario: The inspected snapshot is ready for cutover
- **WHEN** an imported result has been inspected and the user decides whether to cut over
- **THEN** Only after post-import cutover confirmation SHALL the application stop using `tagsflow_ai_db_v1` as active business data and switch active adapters to the authenticated HTTP path. Local snapshot deletion or retention SHALL follow the approved recovery policy. The migration SHALL not require offline editing, local/cloud dual-write, or bidirectional synchronization.

#### Scenario: User inspects an imported result
- **WHEN** the transactional import succeeds
- **THEN** the frontend reloads authorized Cloud data and shows counts, mapped workspace, unresolved outcomes, and safe warnings for inspection
- **THEN** the local snapshot remains intact and no cutover occurs while the decision is pending

#### Scenario: User confirms Cloud cutover
- **WHEN** the user explicitly confirms Cloud migration/cutover after inspecting the result
- **THEN** the authenticated HTTP adapters become the active business-data path
- **THEN** `tagsflow_ai_db_v1` is no longer treated as current business data
- **THEN** local snapshot retention or deletion follows the approved recovery policy

#### Scenario: User cancels or cutover fails
- **WHEN** the user cancels post-import cutover or activation of the authenticated Cloud adapters fails
- **THEN** the local snapshot remains recoverable
- **THEN** the application does not mix local and Cloud data as active business data
- **THEN** the user receives a safe retry or resolution path

### Requirement: Migration privacy, audit, and verification boundaries
Migration responses SHALL use safe Problem Details and summaries. They SHALL not return raw file contents, raw validation dumps, credentials, cookies, tokens, authorization codes, raw prompts, raw provider responses, or internal SQL/provider details. A `LocalDataImport` or `AuditEvent` MAY record actor, workspace, source version/hash, counts, outcome, unresolved-reference categories, and correlation ID, but not the raw payload or secrets.

#### Scenario: Migration verification is planned
- **WHEN** the migration is implemented and its test plan is reviewed
- **THEN** Future migration implementation SHALL include tests for valid imports, malformed JSON, unsupported versions, invalid entity shapes, broken relationships, nested subtasks, tag collisions, member/invitation/omission/unassigned mapping, capacity limits, pre-confirmation no-write behavior, idempotent retries, transaction rollback, credential sanitization, post-import inspection, snapshot retention, and cutover confirmation.

#### Scenario: Import validation fails
- **WHEN** a user submits an invalid snapshot or mapping plan
- **THEN** the system returns a safe error with actionable category or field information
- **THEN** it leaves existing Cloud data and the local snapshot unchanged

#### Scenario: Migration audit is written
- **WHEN** a preflight, import, rollback, or cutover attempt starts, succeeds, fails, or is canceled
- **THEN** safe status or audit metadata records the outcome and correlation information
- **THEN** the event contains no raw snapshot, secret, prompt, response, cookie, token, or authorization code

#### Scenario: Migration tests run
- **WHEN** migration integration tests execute
- **THEN** they use PostgreSQL-compatible persistence and verify transaction, relationship, authorization, idempotency, sanitization, and two-confirmation behavior
- **THEN** they do not require a real Groq credential or a production workspace

### Requirement: Migration remains a future focused implementation capability
This change SHALL define the migration contract only. It SHALL not implement upload endpoints, database tables, frontend migration screens, credential transfer, automatic member identity matching, or Cloud cutover code. Those activities SHALL be split into later focused changes under the Cloud roadmap.

#### Scenario: This OpenSpec change is reviewed
- **WHEN** the `define-tagsflow-ai-cloud-mvp` change is reviewed or archived
- **THEN** no production frontend or backend source is created by this migration capability
- **THEN** the migration contract is available for a later focused implementation proposal

#### Scenario: Migration implementation is proposed later
- **WHEN** a later change implements local-data migration
- **THEN** it references this contract and the canonical backend OpenAPI/database definition
- **THEN** it includes verification and rollback scope without expanding into the entire Cloud MVP
