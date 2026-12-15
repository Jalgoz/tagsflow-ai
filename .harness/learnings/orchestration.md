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

### LRN-ORC-003 — Use non-interactive flags, `-UseBasicParsing`/`curl.exe`, and `NotificationTimeoutSeconds` on Windows PowerShell 5.1
- **Status:** `candidate`
- **Occurrences:** `1`
- **Last Seen:** `2026-12-13`
- **Evidence Runs:** `[establish-backend-foundation-20261213]`
- **Trigger:** Any non-interactive `run_command` execution on Windows PowerShell 5.1 involving HTTP requests, builds, Maven, or Docker.
- **Anti-Pattern:** Calling bare `Invoke-WebRequest` without `-UseBasicParsing` (which invokes the legacy IE COM engine and hangs indefinitely in background sessions, stalling a subagent for ~25 minutes), omitting non-interactive flags, or omitting `NotificationTimeoutSeconds` on `run_command`.
- **Rule:** Prefer `curl.exe -fsS --max-time <sec>` (or `Invoke-WebRequest -UseBasicParsing -TimeoutSec <sec>` / `Invoke-RestMethod -TimeoutSec <sec>`), pass non-interactive flags (`--batch-mode`, `-Confirm:$false`, `-NonInteractive`), and always set `NotificationTimeoutSeconds` (e.g., `30`–`120`s) on `run_command` for network, build, or Docker commands so stalled tasks fail fast.
- **Verification:** Command invocations in subagent/tool logs include non-interactive flags, `-UseBasicParsing` or `curl.exe --max-time`, and an explicit `NotificationTimeoutSeconds` bound.

### LRN-ORC-004 — Reconcile and stop only active work owned by the run
- **Status:** `validated`
- **Occurrences:** `1`
- **Last Seen:** `2026-12-15`
- **Evidence Runs:** `[establish-backend-foundation-20261213]`
- **Trigger:** Retrying or replacing delegated work, cancelling a run, or verifying closure of an orchestrated run.
- **Anti-Pattern:** Leaving active work from the run untracked, or globally terminating agents and treating completed reports as active work.
- **Rule:** Follow the [run lifecycle procedure](../agents/orchestrator.md#run-lifecycle): track and reconcile this run's agent and command handles, and stop only tracked active work owned by this run when replacing or cancelling it. In Codex, a one-shot agent's final result ends its turn and its report may remain visible; interrupt only an applicable active turn. Use the separate Antigravity mapping in the canonical procedure.
- **Verification:** Reconcile every tracked handle against live status or terminal evidence and confirm no owned work remains active; report any unverified termination and leave closure pending.
