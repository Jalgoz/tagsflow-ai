# Cloud MVP Business Domain Knowledge (`define-tagsflow-ai-cloud-mvp`)

Load this file **only** when working on Cloud MVP backend/full-stack features, tenancy, identity, BYOK AI, or local-data migration.
Authoritative specs: `openspec/changes/define-tagsflow-ai-cloud-mvp/specs/{cloud-mvp-contract,cloud-ai-byok,cloud-data-migration}/spec.md`.

---

## 1. The 12 Cloud Domain Entities & Key Invariants

| Entity | Ownership / Scope | Key Fields & Business Invariants |
| --- | --- | --- |
| **`AppUser`** | Global app identity | Linked to stable Keycloak subject; profile/display metadata + timestamps. NEVER stores passwords or raw provider keys. |
| **`Workspace`** | Tenant root | Name/identity, timestamps, `version`, memberships. Always ≥1 `OWNER`; combined `ACTIVE` + relevant `INVITED`/pending memberships ≤ 20. |
| **`WorkspaceMembership`** | Workspace-scoped | Links `Workspace` ↔ `AppUser` (or pending invitation); role (`OWNER` \| `ADMIN` \| `MEMBER`), state, `version`, project memberships. |
| **`WorkspaceInvitation`** | Workspace-scoped | Expiring, single-use invite by email (may precede `AppUser`), role, state, pending project/assignment intent. Raw invite secrets never persisted/logged. |
| **`Project`** | Workspace-scoped | `title`, `description`, `objective`, `inScope`, `outOfScope`, `status` (`active`/`paused`/`completed`), `startDate`/`dueDate` (`DATE`), `version`, relational project memberships. |
| **`Task`** | Project-scoped | `title`, `description`, `inScope`, `outOfScope`, `priority`, fixed `status`, `startDate`/`dueDate`, ≤1 optional assignee, relational `Tag`s, ordered `ChecklistItem`s, `version`. |
| **`Subtask`** | Parent `Task`-scoped | Full work-item fields (priority, status, dates, ≤1 assignee, tags, ordered checklist, `version`). Strictly 1 level deep — NO nested subtasks. |
| **`ChecklistItem`** | Task or Subtask | Ordered `text` + `completed` boolean ONLY. Rejects due date, priority, assignee, or status fields. |
| **`Tag`** | Workspace-scoped catalog | Normalized unique name + display name; relational join table (not free-form copied strings). Inline creation preserved. |
| **`AIProviderCredential`** | **`AppUser`-owned** (NEVER workspace/project) | Provider ID, non-secret model metadata, AES-256-GCM encrypted secret, key version. Persists across workspace switches; write-only over HTTP. |
| **`LocalDataImport`** | Destination `Workspace` | Initiating `AppUser`, source version (`tagsflow_ai_db_v1`), stable source hash, `Idempotency-Key`, safe status & summary counts. Never stores raw backups/secrets. |
| **`AuditEvent`** | Tenant / security-scoped | Actor, action, outcome, target, timestamp, `correlationId`, safe metadata. NEVER stores secrets, raw prompts/responses, cookies, tokens, or raw payloads. |

---

## 2. Tenancy, Roles, Invitations & Authorization Rules
- **First login:** If an authenticated user has no workspace membership, automatically create a personal workspace with `OWNER` membership.
- **Multi-workspace:** Users may belong to multiple workspaces; all business queries/mutations evaluate in the selected workspace context.
- **Roles (`OWNER`, `ADMIN`, `MEMBER`):**
  - `OWNER` & `ADMIN` manage workspace collaboration (memberships, invitations, project memberships) per workspace policy.
  - `MEMBER` accesses ONLY assigned projects where project-scoped access applies; unassigned project/work-item IDs are denied without revealing existence or contents.
- **Capacity cap (20):** Pending relevant invitations count **inside** the 20 limit (not on top). Exceeding 20 returns a stable capacity error with zero state mutation.
- **Invitations:** Single-use and expiring; already-accepted, revoked, or expired links fail cleanly without creating duplicates or leaking data. Pending memberships may carry imported assignment intent but grant **zero access** before acceptance.
- **Assignees & removal:** Task/subtask assignee (max 1) MUST be both a workspace member AND a member of the project. Removing a workspace membership removes project memberships and unassigns all their tasks/subtasks.

---

## 3. Cloud AI BYOK Business Rules (`cloud-ai-byok`)
- **Providers:** **Groq** is the ONLY functional Cloud MVP provider. OpenAI/Anthropic return explicit not-implemented responses (no silent fallback to product keys).
- **Operations:** `generateProjectPlan`, `generateSubtasks`, `suggestPriority`, `summarizeProject`, `listModels`, `testConnection`.
- **Human review & atomicity:**
  - *Project Planner* (top-level tasks only) & *Subtask Generator* (1-level subtasks): untrusted drafts → user reviews/selects/edits → accepted batch executes in **one atomic, idempotent (`Idempotency-Key`) transaction**.
  - *Priority Suggestion*: applied only after explicit user acceptance.
  - *Project Summary*: strictly **read-only**, never mutates data.
  - Canceling review triggers zero mutations; additional instructions, raw prompts/responses, and rejected drafts are transient (never persisted in entities, backups, or `AuditEvent`).

---

## 4. Two-Step `LocalDataImport` Migration & Cutover (`cloud-data-migration`)
- **Step 1 — Pre-Import Plan & Confirmation (Zero Cloud Writes):**
  1. Detect `tagsflow_ai_db_v1`, offer local JSON backup first, show source counts.
  2. Authenticate and pick/create destination `Workspace`.
  3. Explicitly resolve each local simulated member (map to authenticated `AppUser`, existing workspace member, new invitation, omit, or leave unassigned — never guess).
  4. Strip ALL secrets client-side before upload (Groq keys, tokens, cookies, prompts).
  5. Backend runs non-writing preflight validation (schema, 1-level subtasks, enums, dates, tag deduplication, capacity ≤ 20, size limits) and returns a mapping plan + safe warnings.
  6. User explicitly confirms the import plan (canceling writes zero Cloud records).
  7. Import runs in **one atomic transaction** with `Idempotency-Key` + stable source hash (preserving relationships & ordering; subtasks never promoted to tasks).
- **Step 2 — Post-Import Verification & Explicit Cutover:**
  1. Reload Cloud data and show imported summary while keeping local snapshot intact.
  2. User explicitly confirms **Cloud Cutover** → frontend switches to authenticated HTTP/BFF adapters and stops treating `tagsflow_ai_db_v1` as active data (no dual-write or offline sync).
  3. Local snapshot retention/deletion follows approved recovery policy.

---

## 5. Cloud MVP Roadmap (Phases 2–13)
- **P2:** Backend foundation (`establish-backend-foundation`) · **P3:** OpenAPI, Problem Details & Swagger · **P4:** Identity, BFF & session · **P5:** Workspaces, roles & invitations · **P6:** Projects end-to-end · **P7:** Catalog & assignments · **P8:** Tasks, subtasks & checklist · **P9:** Kanban, dashboard & concurrency · **P10:** Groq & BYOK backend migration · **P11:** Local-data migration & Cloud backups · **P12:** Hardening, observability & release readiness · **P13:** Deployment & hosting selection.
- *(Known medium-priority clarifications deferred to their respective phases: exact `OWNER` vs `ADMIN` permission matrix & voluntary leave in P5; expired/duplicate invite counting in P5; `MEMBER` workspace-tag edit rules & `paused`/`completed` mutability in P6–P7; live vs syntactic Groq validation in P10; local snapshot retention policy & importer role in P11.)*
