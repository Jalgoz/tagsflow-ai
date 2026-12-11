# AGENTS.md

These instructions apply to `frontend/` in the TagsFlow AI monorepo.
Follow root [AGENTS.md](../AGENTS.md) for shared governance, branch naming, and Conventional Commits. Run OpenSpec commands from the repository root and npm commands from `frontend/`.

## Component scope & monorepo alignment

- On `main`, `frontend/` currently implements the local-first MVP (browser Local Storage + user-provided Groq API key) and will transition to authenticated HTTP/session adapters consuming the `backend/` OpenAPI snapshot in upcoming Cloud phases.
- The `standalone` branch preserves the local-first frontend at the branch root for GitHub Pages; keep backend dependencies off `standalone`.
- Authoritative product and domain requirements live in the root OpenSpec workspace (`openspec/specs/` for implemented local-first capabilities and `openspec/changes/define-tagsflow-ai-cloud-mvp/` for the Cloud contract). Check those specs instead of guessing business rules.

## Architecture (Ports and Adapters)

Use a modular frontend architecture with four layers:

1. **Presentation Layer**: pages, layouts, UI components, forms, feedback components, tables, Kanban UI.
2. **Application Layer**: use cases, orchestration logic, TanStack Query hooks, mutation hooks, Zod form schemas.
3. **Domain Layer**: entities, business rules, derived calculations, repository ports, AI provider port.
4. **Infrastructure Layer**: Local Storage repositories, `GroqAIProvider`, `MockAIProvider`, and future HTTP repositories / `BackendAIProvider`.

### Dependency rules
- Presentation may depend on Application, Domain, and Shared.
- Application may depend on Domain and ports.
- Infrastructure implements ports.
- Domain MUST NOT depend on React, TanStack Query, Local Storage, HTTP clients, or external AI providers.
- UI components MUST NOT read or write Local Storage or call AI providers directly.

## Persistence, AI, and state boundaries

- **Persistence**: Access data through repository interfaces (`LocalStorage*Repository` today, swappable for `Http*Repository` without changing domain rules). The local MVP uses one versioned Local Storage key: `tagsflow_ai_db_v1`.
- **Derived metrics**: Never persist derived metrics (such as project progress); compute them from domain rules.
- **Backups & secrets**: Never export the Groq API key in local JSON backups.
- **AI provider boundary**: Keep provider details behind `AIProvider` in Infrastructure. Prefer structured JSON responses, validate every AI response with Zod before use, never trust raw model output, and map validated results into domain-friendly DTOs.
- **State management**:
  - **TanStack Query**: asynchronous business data orchestration and mutations.
  - **Zustand**: global UI state only, never business entities.
  - **React local state**: local component interactions.

## Product & UX guardrails

- **Main routes**: `/dashboard`, `/projects`, `/projects/:projectId` (tabs: Overview, Tasks, Kanban, AI Insights), `/tasks`, `/kanban`, `/members`, `/settings`.
- **Kanban boundaries**:
  - Columns are configuration-driven (`Backlog`, `To Do`, `In Progress`, `Blocked`, `Review`, `Done`). Subtasks never appear as independent Kanban cards.
  - Project Kanban is interactive (drag & drop + task creation).
  - Global Kanban (`/kanban`) supports project filtering, status-only drag & drop across columns, and a read-only detail dialog with navigation to existing edit surfaces; it does not support task creation, direct editing/deletion, member/tag mutation, or subtask CRUD.
- **Feedback patterns**:
  - Reuse shared feedback components instead of creating one-off modals or notifications.
  - Every destructive action (and special confirmations such as marking a task `done` with pending subtasks or deleting an assigned member) MUST use the shared `ConfirmDialog` explaining what will be removed or affected.
  - Successful create, update, delete, assignment, status-change, import, export, and AI actions MUST use non-blocking shared toast notifications, not modal dialogs.
- **Forms & inline editing**:
  - Required fields MUST show a visible asterisk (`*`) and validation messages when invalid; optional fields must not show an asterisk.
  - Create, edit, and delete confirmation states MUST be mutually exclusive for the same entity type, and an entity being edited must not remain actionable underneath the edit form.
- **Visual direction**: Polished technical SaaS inspired by Jira and Linear (without cloning), light and dark themes, fixed sidebar, indigo/lavender primary palette, neutral surfaces, and semantic colors (success green, warning amber, danger red, blocked orange-red).

## Stack & coding rules

- **Core stack**: React, TypeScript (strict), Vite, React Router, TanStack Query, Zustand, React Hook Form, Zod, dnd-kit, Recharts, Tailwind CSS, Vitest + React Testing Library.
- Use strict TypeScript and avoid `any`; prefer explicit, reusable types.
- Use arrow functions for components and hooks; keep components small and focused (avoid god components); extract reusable logic into custom hooks.
- Keep domain rules outside React components and do not duplicate business rules across modules.
- Document public module interfaces with JSDoc, complex logic with concise comments, and AI response schemas/formats clearly.
- Do not add dependencies unless justified; preserve future Cloud/backend migration paths.

## Testing & verification

- Unit test domain rules and calculations, test repository adapters independently, test AI response parsing/validation, and cover key user flows.
- Before committing, review the diff and run:
  - From `frontend/`: `npm run lint`, `npm run test`, `npm run build`
  - From repository root: `openspec validate --all --strict`

## OpenSpec, Git & definition of done

- Before significant work, read relevant specs in `openspec/`, propose/review a focused OpenSpec change, and implement only after approval.
- Follow root [AGENTS.md](../AGENTS.md) for branches (`feat/`, `fix/`, `refactor/`, `docs/`, `chore/`), Conventional Commits, and secret hygiene. When preparing commits as an AI agent, summarize changes first, never mix unrelated changes, and never silently include generated or sensitive files.
- A task is done only when it matches the approved spec, respects architectural and port boundaries, compiles and passes lint/tests/build without TypeScript errors, and preserves existing flows.
