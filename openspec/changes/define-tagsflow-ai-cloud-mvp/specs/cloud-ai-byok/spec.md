## ADDED Requirements

### Requirement: Groq-only functional Cloud provider
The Cloud MVP SHALL implement Groq as the only functional AI provider. The AI module SHALL expose provider-neutral application operations for project planning, subtask generation, priority suggestion, project summary, model discovery where supported, and connection testing. OpenAI and Anthropic SHALL remain future adapters only and SHALL not be required for the initial Cloud release.

#### Scenario: User runs a supported Groq operation
- **WHEN** an authorized user requests a supported AI operation with a valid user-owned credential configuration
- **THEN** the application resolves the Groq adapter through the AI provider boundary
- **THEN** the HTTP and domain layers do not expose Groq-specific transport shapes as product contracts

#### Scenario: User selects a future provider
- **WHEN** a user or client requests OpenAI or Anthropic behavior in the Cloud MVP
- **THEN** the system reports that the provider is not implemented for the initial release
- **THEN** it does not silently fall back to a product-owned credential or an unapproved provider

### Requirement: User-owned encrypted AI credentials
Each user SHALL provide their own Groq credential. An `AIProviderCredential` SHALL belong to an `AppUser`, never to a workspace, project, or shared application account. The backend SHALL encrypt credential material with AES-256-GCM using an environment-provided master key before persistence. The raw key SHALL be write-only over HTTP: clients may submit or replace it, but no API response, query, export, or frontend state may return it.

#### Scenario: Credential management is requested
- **WHEN** a user replaces or deletes a stored credential or views its metadata
- **THEN** The credential boundary SHALL support safe deletion and replacement, provider/model metadata that is not secret, encryption key version metadata, and operational failure without exposing ciphertext, plaintext, or authorization headers.

#### Scenario: User saves a Groq key
- **WHEN** an authenticated user submits a valid Groq credential through the approved settings/API flow
- **THEN** the backend validates the request and encrypts the key with AES-256-GCM before persistence
- **THEN** the response confirms configuration without returning the raw key, ciphertext, or authorization header

#### Scenario: User reads AI settings
- **WHEN** the user loads AI settings from any workspace
- **THEN** the response identifies whether the user's Groq credential is configured and exposes approved non-secret model/provider metadata
- **THEN** it does not expose the raw key or a decryptable representation

#### Scenario: User clears a Groq key
- **WHEN** the user explicitly clears their saved Groq credential
- **THEN** the backend removes or invalidates the encrypted credential through the authorized user path
- **THEN** subsequent AI operations report a safe not-configured state without using a stale key

#### Scenario: Workspace membership changes
- **WHEN** a user joins, leaves, or switches workspaces
- **THEN** the user's AI credential remains user-owned and is not copied into workspace data
- **THEN** authorization still controls whether the user may use it for the selected workspace/project context

### Requirement: Secret-safe provider execution boundary
The backend SHALL decrypt a user-owned credential only inside the authorized provider execution boundary and only for the operation that requires it. Provider requests SHALL use bounded, explicitly authorized context. The frontend SHALL never call Groq directly or send a raw credential to a project/task component.

#### Scenario: Provider execution produces operational output
- **WHEN** an authorized provider request produces diagnostic, audit, export, or backup output
- **THEN** Raw prompts, raw provider responses, API keys, ciphertext, authorization headers, session cookies, access tokens, refresh tokens, and authorization codes SHALL never appear in logs, Problem Details, audit events, traces, metrics labels, backups, migration payloads, or support exports.

#### Scenario: Provider request is executed
- **WHEN** the AI module calls Groq for an authorized operation
- **THEN** the credential is available only to the provider transport boundary for that call
- **THEN** logs and telemetry contain safe operation/outcome/correlation metadata without prompt, response, or secret content

#### Scenario: Provider failure is shown
- **WHEN** Groq returns an authentication, network, rate-limit, unavailable, malformed, or unsupported response
- **THEN** the application returns a safe normalized failure with a stable error category
- **THEN** the user-visible response does not include the raw provider payload, key, header, prompt, or response

#### Scenario: Backup or migration contains settings
- **WHEN** a Cloud backup or local-data migration processes AI configuration
- **THEN** it includes only approved non-secret provider/model metadata or an explicit configured/not-configured state
- **THEN** it contains no raw key, encrypted credential material, or recoverable secret

### Requirement: Structured AI input and response validation
AI operations SHALL use bounded, provider-neutral input DTOs and prefer structured JSON responses from Groq. Responses SHALL be parsed and schema-validated before they are transformed into domain-friendly DTOs or presented for review. Frontend adapters SHALL retain the current Zod validation boundary for consumed structured data; backend/provider adapters SHALL enforce an equivalent schema boundary before application use.

#### Scenario: AI output is interpreted by feature
- **WHEN** a validated provider response is presented for an AI feature
- **THEN** Project planner output SHALL contain top-level task suggestions only. Subtask generator output SHALL contain one-level subtask suggestions for the selected parent task. Priority suggestion output SHALL contain one supported priority and a concise reason. Project summary output SHALL contain read-only summary, risks, and next-step information and SHALL not be a mutation instruction.

#### Scenario: Valid structured response arrives
- **WHEN** Groq returns parseable JSON matching the operation schema
- **THEN** the response is transformed into a provider-neutral DTO
- **THEN** only the validated DTO crosses into application or frontend review state

#### Scenario: Malformed or invalid response arrives
- **WHEN** Groq returns malformed JSON, unsupported enum values, generated identifiers, nested subtasks, mutation payloads, or another schema-invalid shape
- **THEN** the operation fails safely before any business mutation
- **THEN** the raw invalid response is not stored or returned to the client

#### Scenario: Provider prompt requests unrelated data
- **WHEN** an AI operation is built for a project or task
- **THEN** its context is limited to the authorized project/workspace data required by that operation
- **THEN** unrelated workspaces, raw Local Storage records, credentials, tokens, and unrestricted settings are omitted

### Requirement: Human review before AI mutation
AI suggestions SHALL be treated as untrusted drafts. Project planner and subtask generator results SHALL require explicit human review, selection, editing where supported, validation, and acceptance before mutation. AI priority suggestions SHALL require explicit human acceptance before applying a priority. A confirmed batch of AI-created tasks or subtasks SHALL be atomic. Project summaries SHALL remain read-only and SHALL never mutate business data.

#### Scenario: Planner returns suggestions
- **WHEN** a valid project planner response is generated
- **THEN** the user can review and select top-level task proposals
- **THEN** no task is created merely because the provider returned a response

#### Scenario: User accepts an AI batch
- **WHEN** the user explicitly accepts one or more validated task or subtask suggestions
- **THEN** the application sends one authorized, idempotent, transactional mutation for the accepted batch
- **THEN** all accepted records are created or none are created

#### Scenario: User cancels review
- **WHEN** the user cancels or closes an AI review surface
- **THEN** no project, task, subtask, member, tag, assignment, Kanban, settings, backup, or migration mutation is sent

#### Scenario: Priority suggestion is displayed
- **WHEN** a valid priority suggestion is returned
- **THEN** the proposed priority and reason are shown as a suggestion
- **THEN** the task or subtask priority changes only after explicit user acceptance

#### Scenario: Project summary is generated
- **WHEN** a valid project summary is returned
- **THEN** the summary, risks, and next steps are displayed as read-only information
- **THEN** no generated task, subtask, priority, tag, assignment, or project mutation control is created from the summary

### Requirement: AI configuration and authorization boundaries
AI operations SHALL require an authenticated session, an authorized workspace/project context, a user-owned configured Groq credential, valid operation input, and a permitted rate. The AI module SHALL not use a workspace-shared product key. AI context SHALL honor workspace and project membership isolation, and AI output SHALL not expand the user's authorization.

#### Scenario: AI is not configured
- **WHEN** the user has no usable Groq credential or selected model requirement is not satisfied
- **THEN** the operation returns a safe not-configured state
- **THEN** no provider request is sent

#### Scenario: User lacks project access
- **WHEN** the user requests a project-scoped AI operation for an unassigned or unauthorized project
- **THEN** the system denies the operation before provider execution
- **THEN** no project data or provider context is disclosed

#### Scenario: AI rate limit is exceeded
- **WHEN** a user exceeds the configured rate or cost guard for a sensitive AI operation
- **THEN** the system returns a safe rate-limit outcome
- **THEN** it does not decrypt or send another provider request for the rejected attempt

### Requirement: AI transient data and audit safety
Additional instructions, raw prompts, raw responses, rejected outputs, and generated summaries SHALL remain transient unless they become approved domain data through the explicit human-review mutation path. They SHALL not be persisted in application entities, Local Storage backups, Cloud backups, `AuditEvent`, traces, or logs.

#### Scenario: An AI action is audited
- **WHEN** an AI action emits an audit event
- **THEN** Audit events for AI actions MAY record safe metadata such as actor, workspace, operation type, model identifier where non-secret, outcome category, resource IDs, duration category, and correlation ID. They SHALL not record prompt or response content.

#### Scenario: AI operation is retried or cleared
- **WHEN** the user retries, clears, cancels, or leaves an AI workflow
- **THEN** transient instructions, prompts, responses, and summaries are removed from active workflow state according to the frontend session boundary
- **THEN** no raw AI content is persisted as business data or backup data

#### Scenario: AI acceptance creates business data
- **WHEN** a user accepts a validated AI suggestion
- **THEN** only the approved domain fields are persisted through the normal project/task/subtask mutation path
- **THEN** the raw prompt and raw provider response remain excluded from the persisted entity and audit event

### Requirement: AI provider security and verification strategy
The future backend SHALL test AI provider resolution, missing-credential gating, AES-256-GCM credential handling, redaction, structured response validation, human-review boundaries, atomic batch creation, tenant authorization, idempotency, rate limiting, and normalized provider failures. External Groq HTTP behavior SHALL be simulated with WireMock or an equivalent isolated test boundary; tests SHALL not require real user keys.

#### Scenario: Secret-redaction tests run
- **WHEN** provider errors, Problem Details, logs, audit events, traces, backups, and migration payloads are inspected in tests
- **THEN** raw keys, encrypted credential material, authorization headers, cookies, tokens, prompts, and responses are absent

#### Scenario: Invalid AI output tests run
- **WHEN** malformed JSON, schema-invalid JSON, unsupported statuses/priorities, generated IDs, nested subtasks, or mutation instructions are supplied
- **THEN** the tests verify that no business mutation occurs

#### Scenario: Atomic review acceptance tests run
- **WHEN** one item in an accepted AI batch fails authorization or validation
- **THEN** the tests verify that no item in the batch is committed
- **THEN** a retry with the same `Idempotency-Key` is deterministic and non-duplicating
