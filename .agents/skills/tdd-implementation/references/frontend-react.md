# Frontend Implementation Reference (React 19 + TypeScript 6 + Vite 8)

Load this reference **only** when implementing slices under `frontend/`.

## 1. Strict TypeScript & Component Craft
- Strict TypeScript everywhere; **never** use `any` (use `unknown` + Zod/type guards or explicit reusable types).
- Always use **arrow functions** for React components and custom hooks (`export const TaskCard = (...) => { ... }`).
- Keep components small, cohesive, and single-purpose — avoid god components; extract reusable UI logic into custom hooks.
- Document public module interfaces with concise JSDoc and non-obvious logic with brief comments.

## 2. Ports & Adapters Boundaries
- `src/domain/`: pure TypeScript entities, invariants, calculations (e.g., derived project progress), and port interfaces. **Zero** imports from React, TanStack Query, Zustand, `localStorage`, HTTP, or Groq.
- `src/application/`: use cases, query/mutation hooks, Zod form schemas depending only on `domain`, ports, and `shared`.
- `src/infrastructure/`: concrete adapters (`LocalStorage*Repository`, `GroqAIProvider`, `MockAIProvider`, future `Http*Repository`, `BackendAIProvider`).
- `src/presentation/`: UI components, forms, layouts, pages — **never** access `localStorage` or call Groq/HTTP directly.

## 3. State, AI & Persistence Guardrails
- **TanStack Query** for async business state & mutations; **Zustand** for global UI state only; React `useState` for local component state.
- Never persist derived metrics (compute them from domain rules).
- Never export the Groq API key in local JSON backups.
- Validate all AI responses with **Zod** before converting into domain DTOs; never trust raw model output.

## 4. UX & Feedback Invariants
- Reuse shared `ConfirmDialog` for every destructive action (and completing a task with pending subtasks, or deleting an assigned member).
- Reuse shared non-blocking **toasts** for success feedback (create, update, delete, assign, status change, import/export, AI actions).
- Required fields show `*` and validation error messages; optional fields never show `*`.
- Create, edit, and delete confirmation states for the same entity type MUST be mutually exclusive; an entity being edited must not remain actionable underneath the edit form.
- Global Kanban (`/kanban`): status-only drag & drop + read-only detail dialog only.

## 5. Testing Standards (Vitest + React Testing Library)
- Always await async mutation/query state transitions (`waitFor` / `findBy*`) before asserting UI or repository state.
- Test domain calculations and Zod parsers with fast pure unit tests.
- Run commands from `frontend/`: `npm run lint`, `npm run test`, `npm run build`.
