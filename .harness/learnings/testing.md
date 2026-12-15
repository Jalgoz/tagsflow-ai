# Testing Learnings Ledger (`LRN-QA-*`)

Curated, deduplicated lessons learned from unit tests, React Testing Library flows, Testcontainers, and QA verification.
Read by **QA Planner**, **Implementation**, **Code Reviewer**, and **QA Tester**. Maintained ONLY by **Learning Agent**.

---

## Active Learnings

### LRN-QA-001 — Always await async mutation state before asserting in React tests
- **Status:** `validated`
- **Occurrences:** `1`
- **Last Seen:** `2026-12-10`
- **Evidence Runs:** `[commit:aac5eef]`
- **Trigger:** Writing or updating Vitest + React Testing Library tests that trigger TanStack Query mutations (e.g., creating/updating/deleting tags, tasks, or members).
- **Anti-Pattern:** Asserting UI or repository state synchronously right after firing a click/submit event, causing flaky timing failures.
- **Rule:** Always await the settled async UI/mutation state (`await waitFor(...)` or `await screen.findBy...`) before asserting post-mutation outcomes.
- **Verification:** Re-run targeted Vitest suite and check async assertions in `Code Reviewer`.

### LRN-QA-002 — Never substitute H2 for PostgreSQL in backend integration tests
- **Status:** `validated`
- **Occurrences:** `1`
- **Last Seen:** `2026-12-10`
- **Evidence Runs:** `[establish-backend-foundation-baseline]`
- **Trigger:** Adding persistence, Flyway migration, locking, or query-scoping integration tests under `backend/`.
- **Anti-Pattern:** Using H2 in-memory database to avoid Docker startup time, masking real PostgreSQL SQL/Flyway/locking behavior.
- **Rule:** Always use **PostgreSQL Testcontainers** (`PostgreSQL 18.x`) for backend persistence integration probes.
- **Verification:** `QA Tester` and `Code Reviewer` verify `pom.xml` and test classes contain zero H2 dependency or fallback.

### LRN-QA-003 — Never assert local `.env` absence in automated unit tests
- **Status:** `candidate`
- **Occurrences:** `1`
- **Last Seen:** `2026-12-13`
- **Evidence Runs:** `[establish-backend-foundation-20261213]`
- **Trigger:** Writing configuration, startup fail-fast, or secret-hygiene unit tests in `backend/` or `frontend/`.
- **Anti-Pattern:** Asserting `Path.of(".env").doesNotExist()` in automated unit tests when `.env` is a documented git-ignored local developer file (`cp .env.example .env`), causing false failures in local developer workspaces.
- **Rule:** Enforce `.env` non-commit guarantees via `.gitignore`, `hook-guard.mjs`, and `check-secrets.mjs` (or git-tracked checks), never by asserting `.env` is absent on disk in unit tests.
- **Verification:** `Code Reviewer` checks secret-hygiene tests remain compatible with local `.env` files while `check-gates.mjs` (`secrets-scan`) verifies zero tracked secrets.
