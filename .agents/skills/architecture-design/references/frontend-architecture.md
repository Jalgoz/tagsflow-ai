# Frontend Architecture Reference (TagsFlow AI)

Load this reference **only** when `component` is `frontend` or `shared-contract`.

## 1. Layered Ports & Adapters (`frontend/src/`)

| Layer | Folder | Allowed Dependencies | Forbidden |
| --- | --- | --- | --- |
| **Presentation** | `src/presentation/` | `application`, `domain`, `shared` | Direct `localStorage`, direct Groq/HTTP calls, business calculation logic |
| **Application** | `src/application/` | `domain`, ports, `shared` | Concrete storage/provider implementations, React UI components |
| **Domain** | `src/domain/` | Pure TypeScript only (`shared` constants/types if pure) | React, TanStack Query, Zustand, `localStorage`, HTTP, Groq |
| **Infrastructure** | `src/infrastructure/` | Implements `domain` ports (`LocalStorage*`, `GroqAIProvider`, future `Http*`, `BackendAIProvider`) | UI components |
| **App Composition** | `src/app/` | Wires adapters/providers and routes | Domain business logic |

## 2. State & Data Boundaries

- **TanStack Query**: async business data fetching, caching, invalidation, and mutations.
- **Zustand**: global UI state ONLY (sidebar, theme/UI preferences, modals) — NEVER business entities.
- **React local state**: component-local interactive state.
- **Derived metrics** (e.g., project progress): computed on read from domain rules; NEVER persisted.

## 3. Cloud Transition Readiness (Monorepo `main` vs `standalone`)

- Keep business logic behind repository ports (`ProjectRepository`, `TaskRepository`, etc.) and `AIProvider` so swapping `LocalStorage*Repository` → `Http*Repository` and `GroqAIProvider` → `BackendAIProvider` requires zero domain rewrites.
- In Cloud phases:
  - Consume the synchronized OpenAPI snapshot owned by `backend/`.
  - React NEVER stores access or refresh tokens (authentication uses server-side `HttpOnly`/`Secure` BFF session cookies + CSRF).
  - Never leak backend dependencies onto the `standalone` GitHub Pages branch.

## 4. UX & Contract Invariants to Preserve in Design

- Shared feedback components only (`ConfirmDialog`, shared toasts — no ad-hoc modals/alerts).
- Required fields show `*` + validation messages; optional fields have no `*`.
- Mutually exclusive create / edit / delete confirmation states per entity type.
- Global Kanban (`/kanban`): project filter + status-only drag & drop + read-only detail dialog; never add create/edit/delete/subtask CRUD there.
- AI responses: structured JSON validated with Zod before mapping to domain DTOs.
