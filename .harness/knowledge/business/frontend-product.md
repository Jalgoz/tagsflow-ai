# Implemented Local-First Product Knowledge (`openspec/specs/` & `frontend/`)

Load this file **only** when analyzing or modifying existing UI/local-first product flows (or preserving behavior during Cloud transition). Grounded in all 21 canonical specs under `openspec/specs/` and `frontend/src/`.

---

## 1. Routes & Navigation Structure
- `/dashboard` — Read-only executive metrics, status/priority Recharts bar charts, project health rows, upcoming deadlines (7-day default window), blocked tasks; cards/rows navigate to `/projects` or `/tasks` with query params.
- `/projects` — Project list & creation.
- `/projects/:projectId` — 4 tabs: **Overview**, **Tasks** (`ProjectTasksPanel`), **Kanban** (`ProjectKanbanPanel`), **AI Insights** (`AIProjectSummaryPanel` + `AIProjectPlannerPanel`).
- `/tasks` — Global tasks table across all projects (search, filters, sorting, expandable `TaskSubtaskArea`, edit/delete existing tasks; **NO** global task or subtask creation).
- `/kanban` — Global Kanban across projects (project/priority/assignee/tag filters, **status-only** drag & drop with `done` warning, read-only detail dialog linking to `/projects/:projectId` or `/tasks`; **NO** creation, direct full edit, delete, member/tag mutation, or subtask CRUD).
- `/members` — Members tab + Tags tab ("Members and tags").
- `/settings` — Appearance (`light`/`dark`), Groq AI config, JSON backup export/import, Demo data loader, Reset local data.

---

## 2. Core Entity Business Behavior (Implemented)
- **Projects:** `title` required (`*`), optional `description`, `objective`, `inScopeContent`, `outOfScopeContent`, `startDate`/`dueDate` (`dueDate >= startDate`), `status` (`active` | `paused` | `completed`). Deletion uses `ConfirmDialog`, cascades to tasks & subtasks, shows toast, navigates to `/projects`.
- **Tasks & Subtasks:** Required `title`, `status` (6 fixed statuses), `priority` (4 levels); optional description/scope/dates (`dueDate >= startDate`), optional single `assigneeMemberId`, `tagIds`, `checklist`.
  - **1-level subtasks only** (no nested subtasks; never independent Kanban cards).
  - **Completion guard:** moving a task to `done` with ≥1 non-`done` subtask triggers `ConfirmDialog` across all surfaces (Project Tasks, Project Kanban, Global Tasks, Global Kanban).
  - **Mutually exclusive edit states:** editing a task/subtask hides the underlying actionable card and closes competing create/edit/delete dialogs.
- **Checklists:** Strictly `{ text: string, completed: boolean }` — no due date, priority, assignee, or status.
- **Tags:** Reusable global catalog with trimmed case-insensitive `findOrCreateTagByName`. Deletion shows `ConfirmDialog` with usage counts across tasks/subtasks and strips the tag on confirm.
- **Members:** Local simulated collaborators (`name` required; optional `email`, `role`, `avatar`). Assigned via existing catalog only (no inline member creation in task forms). Deletion shows `ConfirmDialog` with project/task/subtask counts and removes project membership + unassigns tasks/subtasks.
- **Onboarding & Demo Data:** First launch triggers `OnboardingGate` ONLY when local business data is empty AND `tagsflow_ai_onboarding_v1` is not completed. Choices: `"Start empty"` or `"Load demo data"` (`"Development of a SaaS Frontend Platform"` — 1 project, 4 members, 6 tags, 6 tasks across all statuses, 7 subtasks, checklists). Demo data behaves as normal editable/deletable data.
- **Settings & Local Backup:** JSON export **excludes** `aiProvider.apiKey` (exports `hasApiKey` boolean only). Import validates JSON syntax (`malformed_json`), version === `1` (`unsupported_version`), and strict shape (`invalid_shape`), previews counts, requires `ConfirmDialog`, and strips any `apiKey` to `null`. Saving a Groq key shows a local-storage warning `ConfirmDialog`.

---

## 3. The 4 Implemented AI Features (All Human-in-the-Loop, Transient State Only)
All 4 require configured `apiKey` + `selectedModelId`, validate structured JSON with strict Zod schemas, and **never** persist prompts, instructions, raw responses, or rejected drafts:

1. **AI Project Planner** *(Project Detail > AI Insights)*: Bounded project + up to 8 tasks + 12 tags + 10 members + optional instructions (max 1200 chars) → editable top-level task draft cards (matches existing tags only; ignores unknown tags; no IDs/subtasks/member assignments) → requires explicit selection + `ConfirmDialog` (`Insert selected`).
2. **AI Subtask Generator** *(TaskSubtaskArea > "Generate subtasks")*: Bounded project + parent task + up to 15 existing subtasks + optional instructions (max 1200 chars) → editable 1-level subtask drafts (with optional checklists & existing tags) → requires `ConfirmDialog` (`Insert selected`); tracks `isInserted` per draft to prevent duplicates on partial failures.
3. **AI Priority Suggestion** *(Task action menu)*: Bounded project + task (checklist/tags/assignee/subtask progress) + up to 5 sibling tasks + optional instructions (max 800 chars) → `{ suggestedPriority, rationale (<=240 chars) }` → requires explicit `"Apply priority"` click (mutates ONLY `task.priority`; disabled if already same priority).
4. **AI Project Summary** *(Project Detail > AI Insights — **strictly read-only**)*: Bounded project + derived `progressPercent`, status/priority counts, blocked/overdue/upcoming tasks (14-day window), completed work, and optional instructions (max 1000 chars) → `{ summary, health ('on_track'|'at_risk'|'blocked'), risks, blockers, nextSteps, notableCompletedWork }` (max 6 items/list; Zod explicitly rejects mutation keys/verbs); zero mutation controls.

---

## 4. Shared UX Feedback Rules (Must Preserve)
- All destructive or risky confirmations use `ConfirmDialog`; focused modal forms use `FocusedFormDialog`; all success/error outcomes use non-blocking `ToastProvider` toasts (4000ms success / 6000ms error).
- Required fields show `*` + inline validation messages; optional fields never show `*`.
