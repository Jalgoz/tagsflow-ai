# Frontend Learnings Ledger (`LRN-FE-*`)

Curated, deduplicated lessons learned from frontend implementation, code reviews, and UI bugs.
Read by **Implementation** and **Code Reviewer** before working on `frontend/`. Maintained ONLY by **Learning Agent** (promotions to `frontend/AGENTS.md` or skills require human approval).

---

## Entry Format
- **ID:** `LRN-FE-NNN`
- **Status:** `candidate` | `validated` | `promoted` | `retired`
- **Occurrences:** `<integer>` (at `>= 2`, Learning Agent drafts `.harness/learnings/proposals/PROP-<ID>.md`)
- **Last Seen:** `YYYY-MM-DD`
- **Evidence Runs:** `[<runId or commit>]`
- **Trigger:** When this rule applies
- **Anti-Pattern:** What went wrong
- **Rule:** What to do instead
- **Verification:** How to confirm compliance

---

## Active Learnings

### LRN-FE-001 — Keep UI layers decoupled from Local Storage and AI providers
- **Status:** `validated`
- **Occurrences:** `1`
- **Last Seen:** `2026-12-10`
- **Evidence Runs:** `[baseline-governance]`
- **Trigger:** Creating or modifying any component or page under `frontend/src/presentation/`.
- **Anti-Pattern:** Calling `localStorage`, Groq fetch calls, or derived progress calculations directly inside React components.
- **Rule:** Always go through Application hooks/use cases backed by Domain ports (`LocalStorage*Repository`, `AIProvider`) so the upcoming Cloud HTTP swap requires zero UI/domain rewrites.
- **Verification:** Code Reviewer inspects imports in `src/presentation/` and `src/domain/` against `frontend-checklist.md`.
