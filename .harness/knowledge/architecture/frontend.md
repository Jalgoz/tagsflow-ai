# Frontend Technical Architecture Knowledge (`frontend/`)

Load this file **only** when working on `frontend/` or `shared-contract` tasks. Grounded directly in `frontend/src/`.

---

## 1. Ports & Adapters Layer Map (`frontend/src/`)

| Layer | Directory | Exact Implemented Contents |
| --- | --- | --- |
| **Domain** *(pure TS — zero React/Query/Storage/Groq imports)* | `src/domain/` | `constants/` (`PRIORITIES`, `PROJECT_STATUSES`, `TASK_STATUSES`); `entities/` (`Project`, `Task`, `Subtask`, `ChecklistItem`, `Member`, `Tag`, `AppSettings`, `ExportableAppSettings`, `LocalBackupData`); `ports/` (`ProjectRepository`, `TaskRepository`, `SubtaskRepository`, `MemberRepository`, `TagRepository`, `SettingsRepository`, `LocalBackupRepository`); `ai/` (`AIProvider` + all request/result DTOs); `rules/` (`calculateTaskProgress`, `calculateProjectProgress`, `isOverdueItem`, `getOverdueTasks`, `getUpcomingDeadlineTasks`, `requiresTaskCompletionConfirmation`, `validateOneLevelSubtaskInput`, `validateChecklistItem`). |
| **Application** | `src/application/` | Dependency-injection Context providers (`*RepositoryProvider`, `AIProviderResolverProvider`), query keys (`*-query-keys.ts`), use cases, Zod form schemas, and TanStack Query hooks per domain (`projects`, `tasks`, `subtasks`, `members`, `tags`, `settings`, `onboarding`, `dashboard`, `ai`). |
| **Infrastructure** | `src/infrastructure/` | `local-storage/` (`LocalStorageDatabase`, strict Zod `localDatabaseSchema` v1 with recovery fallback, `LocalStorage*Repository` adapters, `LocalStorageBackupRepository`, `LocalStorageOnboardingStateRepository`, `InMemoryStorageAdapter` for tests); `ai/` (`GroqAIProvider` using `response_format: json_object` + `temperature: 0.2` + `redactSecrets`, `MockAIProvider`, `parseStructuredAIResponse`, strict Zod schemas for all 4 AI features). |
| **Presentation** | `src/presentation/` | `layouts/AppShell.tsx`, `pages/` (`DashboardPage`, `ProjectsPage`, `ProjectDetailPage`, `TasksPage`, `KanbanPage`, `MembersPage`, `SettingsPage`, `OnboardingPage`, `NotFoundPage`), `components/` (forms, Kanban panels, AI dialogs/panels, `OnboardingGate`), `feedback/` (`ConfirmDialog`, `FocusedFormDialog`, `ToastProvider`, `useToast`). |
| **Shared** | `src/shared/constants/` | `routes.ts` (`APP_ROUTE_PATHS`, `APP_NAV_ITEMS`), `kanban.ts` (`KANBAN_COLUMNS`), `tasks.ts` (`TASK_STATUS_LABELS`, `TASK_PRIORITY_LABELS`), `storage.ts` (`tagsflow_ai_db_v1`, `tagsflow_ai_onboarding_v1`). |
| **App Composition** | `src/app/` | `App.tsx` (wires `QueryClient` with `refetchOnWindowFocus: false, retry: false`, `createLocalStorageRepositories()`, `createAIProviderResolver()`, nested providers, `<AppThemeSync />`, and `BrowserRouter` routes). |

---

## 2. State Management Reality & Boundaries
- **Persisted entities & async AI:** Managed exclusively via **TanStack Query** (`@tanstack/react-query`) backed by React Context repository/provider injection.
- **Zustand:** Installed in `frontend/package.json` per foundation spec, but **0 Zustand stores currently exist in `frontend/src/`** — reserve Zustand strictly for future cross-tree global UI state (never business entities).
- **Local transient UI state:** Managed with React `useState` / `useRef` (filters, search/sort, active modal interaction states, AI drafts, drag `activeId`, `ToastProvider` queue).
- **Theme sync:** `AppThemeSync.tsx` reads `useSettings()` and sets `document.documentElement.dataset.theme` (`data-theme`).

---

## 3. Persistence, Cascades & Cloud Swap Readiness
- **Storage keys:**
  - `tagsflow_ai_db_v1`: versioned JSON DB (`version: 1`, `projects`, `tasks`, `subtasks`, `members`, `tags`, `settings`), validated with strict Zod schemas (recovers cleanly to empty DB if corrupted).
  - `tagsflow_ai_onboarding_v1`: `{ version, completed }` onboarding state.
- **Repository cascades (implemented in LocalStorage adapters):**
  - Deleting a `Project` deletes its `Task`s and child `Subtask`s.
  - Deleting a `Task` updates `project.taskIds` and deletes child `Subtask`s.
  - Deleting a `Member` removes the ID from `project.memberIds` and sets `assigneeMemberId: null` on tasks/subtasks.
  - Deleting a `Tag` removes the ID from `task.tagIds` and `subtask.tagIds`.
- **Cloud swap seam:** Replacing `LocalStorage*Repository` with `Http*Repository` and `GroqAIProvider` with `BackendAIProvider` in `src/app/App.tsx` preserves all Domain and Application hooks; Cloud frontend will consume the OpenAPI 3.1 snapshot from `backend/` and rely on `HttpOnly`/`Secure` BFF cookies (zero browser token storage).

---

## 4. Known Implementation Gaps & Testing Setup
- **Testing stack:** Vitest + React Testing Library + `InMemoryStorageAdapter` + `MockAIProvider` (run from `frontend/`: `npm run lint`, `npm run test`, `npm run build`). Always await async TanStack Query mutations (`waitFor` / `findBy*`) before asserting (`LRN-QA-001`).
- **Known UI/model gaps to keep in mind (do not assume already wired):**
  - `Task` currently has no `completedAt` timestamp, so Dashboard `completedThisWeek` / `recentlyCompletedWork` explicitly report `isAvailable: false`.
  - `ProjectDetailPage.tsx` Overview tab currently displays a static `0%` placeholder while Dashboard and AI Project Summary compute real `calculateProjectProgress`.
  - `@tanstack/react-table` is installed in `frontend/package.json` per `project-foundation` spec, though not currently imported in `frontend/src/`.
