# Orchestration & Workflow Learnings Ledger (`LRN-ORC-*`)

Curated, deduplicated lessons learned from agent routing, branch hygiene, context discipline, retries, and tool compatibility.
Read by **Orchestrator** and **Process Evaluator**. Maintained ONLY by **Learning Agent**.

---

## Active Learnings

### LRN-ORC-001 — Always verify active Git branch right before committing
- **Status:** `validated`
- **Occurrences:** `1`
- **Last Seen:** `2026-12-10`
- **Evidence Runs:** `[harness-phase-2-concurrent-branch]`
- **Trigger:** Any commit or branch operation in a workspace where parallel agents or tools may also operate.
- **Anti-Pattern:** Assuming the checked-out branch from an earlier turn is still active, risking committing harness work onto another feature branch (or a protected branch).
- **Rule:** Check `git branch --show-current` in the exact same command before `git commit` and abort if it does not match the expected focused branch.
- **Verification:** Pre-commit branch assertion + `.agents/hooks.json` (`hook-guard.mjs`) blocking `main` and `standalone`.

### LRN-ORC-002 — Do not regenerate planning for already-approved OpenSpec changes
- **Status:** `validated`
- **Occurrences:** `1`
- **Last Seen:** `2026-12-10`
- **Evidence Runs:** `[harness-phase-1-baseline]`
- **Trigger:** Starting work on a pending task inside an approved OpenSpec change (e.g., `establish-backend-foundation`).
- **Anti-Pattern:** Running `Business Analyst` and `Architect` again on an already-approved change, wasting tokens and risking unintended spec drift.
- **Rule:** Verify `openspec status --change "<name>" --json`; if planning artifacts are `done`, skip `Business Analyst` and `Architect` and go straight to `Spec Validation → QA Planner → Implementation`.
- **Verification:** Checked by `Process Evaluator` against `.harness/evals/process-rubric.md`.
