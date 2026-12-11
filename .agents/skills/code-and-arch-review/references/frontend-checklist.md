# Frontend Code & Architecture Review Checklist

Load this checklist **only** when reviewing changes in `frontend/`.

## Architecture & Boundaries (Blocker if violated)
- [ ] `src/domain/` contains zero imports from React, TanStack Query, Zustand, `localStorage`, HTTP, or Groq.
- [ ] `src/presentation/` never reads/writes `localStorage` or calls Groq/HTTP directly.
- [ ] Business logic stays behind repository ports and `AIProvider` (preserves future HTTP/Cloud swap).
- [ ] Derived metrics (e.g., project progress) are computed, never persisted.
- [ ] Groq API key is never exported in JSON backups.

## TypeScript & Code Craft (Major if violated)
- [ ] Strict TypeScript with zero `any`; explicit reusable types used.
- [ ] React components and custom hooks use arrow functions.
- [ ] Components remain small and focused (no god components); reusable logic extracted into custom hooks.
- [ ] TanStack Query manages async business data; Zustand stores global UI state only (no business entities).
- [ ] AI responses are validated with Zod before mapping to domain DTOs.
- [ ] No unused imports, dead code, `console.log` debug leftovers, or unjustified new dependencies.

## UX & Behavioral Guardrails (Major if violated)
- [ ] Destructive actions (and task done with pending subtasks / assigned member deletion) use shared `ConfirmDialog`.
- [ ] Success feedback uses shared non-blocking toasts, not modals.
- [ ] Required form fields display `*` and validation messages; optional fields omit `*`.
- [ ] Create, edit, and delete confirmation states are mutually exclusive for the same entity type.
- [ ] Global Kanban (`/kanban`) remains status-only drag & drop + read-only detail dialog.

## Tests (Major if violated)
- [ ] New/changed domain rules, Zod parsers, and critical UI flows have meaningful Vitest / RTL tests.
- [ ] Async mutations/state updates are properly awaited (`waitFor` / `findBy*`) before assertions (no flaky timing).
