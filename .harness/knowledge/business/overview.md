# Business & Product Overview (TagsFlow AI)

Executive product knowledge map for **Business Analyst** (and read by `Architect`, `QA Planner`, `Codebase Investigator`).
Load **only** the domain module relevant to the current task:
- Implemented local-first product capabilities → `.harness/knowledge/business/frontend-product.md`
- Cloud MVP collaboration, tenancy, BYOK & migration domain → `.harness/knowledge/business/cloud-domain.md`

---

## 1. Product Vision & Target Users
TagsFlow AI is an AI-assisted technical project management application designed for **individual developers, freelancers, technical students, and small technical teams** (up to 20 members per workspace in Cloud MVP).
- **Core differentiator:** Practical human-in-the-loop AI assistance (Project Planner, Subtask Generator, Priority Suggestion, Project Summary) combined with clean Jira/Linear-inspired project & Kanban workflows — **never** autonomous unreviewed AI edits.
- **Two product postures:**
  - **Standalone (`standalone` branch / GitHub Pages):** Browser-local (`tagsflow_ai_db_v1`), simulated local members, user-provided Groq key in browser storage, JSON backup export/import.
  - **Cloud MVP (`main` roadmap, Phases 2–13):** Online-first collaborative app with Keycloak login, multi-workspace tenancy, PostgreSQL as source of truth, encrypted server-side user BYOK Groq keys, and explicit 2-step migration from `tagsflow_ai_db_v1`.

---

## 2. Golden Business Invariants (MUST NEVER Be Broken)
Every new spec or change MUST preserve these approved invariants unless the user explicitly approves a breaking contract change:

1. **Fixed workflow enums (no custom workflows):**
   - Project status: `active` | `paused` | `completed`
   - Task & Subtask status: `backlog` | `todo` | `in_progress` | `blocked` | `review` | `done`
   - Priority: `low` | `medium` | `high` | `urgent`
2. **Hierarchy & depth:** `Project → Task → Subtask` (strictly **1 level deep** — NO nested subtasks). `ChecklistItem` belongs to a Task or Subtask and has ONLY `text` + `completed` boolean (never due date, priority, assignee, or status).
3. **Derived progress (never persisted):**
   - Task without subtasks: `100%` if `done`, else `0%`.
   - Task with subtasks: `completed subtasks / total subtasks`.
   - Project progress: average progress of its top-level tasks (`0%` if none).
4. **Completion warning:** Marking a task `done` when it still has pending subtasks is allowed ONLY after explicit user confirmation.
5. **Kanban boundaries:**
   - Subtasks NEVER appear as independent Kanban cards.
   - **Project Kanban:** interactive drag & drop + task creation.
   - **Global Kanban (`/kanban`):** project filter + **status-only** drag & drop (with `done` warning) + read-only detail dialog (may link to edit surface); **NO** task creation, direct editing/deletion, member/tag mutation, or subtask CRUD.
6. **Global Tasks (`/tasks`):** search, filter, sort, edit, delete, expand subtasks — **NO** task creation in MVP.
7. **Assignment & deletion integrity:** At most 1 assignee per task/subtask. Deleting a member / removing a workspace membership requires confirmation and cleans up project membership + unassigns their tasks and subtasks.
8. **Workspace capacity & ownership (Cloud):** Combined `ACTIVE` + relevant `INVITED`/pending memberships per workspace **MUST NOT exceed 20**; every workspace **MUST always retain at least one `OWNER`**.
9. **AI safety & secrecy:** AI outputs are untrusted drafts requiring explicit human review/confirmation before mutation; Project Summary is strictly read-only; Groq API keys are NEVER exported in backups, returned over HTTP, or logged.

---

## 3. Explicit Cloud MVP Non-Goals (Do Not Spec Unless Explicitly Re-Scoped)
Offline editing, bidirectional local/cloud sync, dual-write, WebSockets/realtime collaboration, custom workspace/project roles, custom Kanban columns/workflows, billing/subscriptions, file attachments, comments, chat, mentions, automatic notifications, public third-party APIs, autonomous AI mutations, OpenAI/Anthropic runtime support in Cloud MVP (future adapters only), external search, heavy analytics/data warehouse.
