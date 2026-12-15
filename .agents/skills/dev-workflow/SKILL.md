---
name: dev-workflow
description: >-
  Orchestrate end-to-end task execution in TagsFlow AI, including dynamic task classification,
  conditional routing, multi-slice subagent delegation, retry/escalation handling, recovery state,
  and the strict Finish Task verification gate. Use at the start and completion of every orchestrated task.
---

# Development Workflow & Finish Task Gate

Follow this procedure when coordinating any non-trivial task in `Jalgoz/tagsflow-ai` (Antigravity or Codex).

## Step 1: Pre-Flight & Recovery Check

1. Check Git branch and working tree (`git branch --show-current`, `git status --short`).
   - **Hard stop:** Never commit or push directly to `main` or `standalone`. Create or switch to a focused branch (`feat/`, `fix/`, `refactor/`, `docs/`, `chore/`) before editing.
2. Check active OpenSpec changes dynamically via `openspec list --json` (compatible with OpenSpec 1.3.x and 2.3+).
3. Check `.harness/runs/` for an interrupted `state.json` matching the current task; if present, resume from the last incomplete stage without re-running already-passed stages unless their inputs changed.

## Step 2: Classify & Emit 5-Line Routing Card

Classify the task across 4 axes:
- **Type:** `question-and-investigation` | `new-feature` | `approved-openspec-task` | `bugfix` | `architecture-change` | `docs-only` | `security-sensitive` | `harness-change`
- **Risk:** `low` | `medium` | `high` | `critical`
- **Component:** `frontend` | `backend` | `shared-contract` | `openspec` | `harness` | `monorepo`
- **OpenSpec state:** `none` | `draft` | `approved-with-pending-tasks`

Print this exact 5-line **Routing Card** before invoking subagents:

```text
Tipo:       <taskType> (<component>)
Riesgo:     <riskLevel> (<short reason>)
Flujo:      <ordered active stages>
Omitidos:   <skipped stages and why, or "ninguno">
Aprobación: <human approval checkpoints>
```

## Step 3: Conditional Routing Matrix

| Condition | Active Pipeline |
| --- | --- |
| **Question / codebase or DB investigation** (read-only Q&A) | Delegate directly to `Codebase Investigator` (no planning, implementation, or review stages; no `runs/` telemetry required unless part of a larger task) |
| **Approved OpenSpec change with pending tasks** (e.g., `establish-backend-foundation`) | **Skip** `Business Analyst` and `Architect` → `Spec Validation` → `QA Planner` → `Implementation` (1..N slices) → `Code Reviewer` + `QA Tester` (+ `Security Reviewer` if security-relevant) → `Process Evaluator` → `Learning Agent` |
| **New feature or architectural change** (no approved spec) | `Business Analyst` → `Architect` → **[Human Approval of OpenSpec]** → `Spec Validation` → `QA Planner` → `Implementation` → Independent Reviews → **[Human Approval if critical]** → `Process Evaluator` → `Learning Agent` |
| **Bugfix** (within existing approved spec) | `QA Planner` (reproduction test) → `Implementation` (TDD fix) → `Code Reviewer` + `QA Tester` (+ `Security Reviewer` if security bug) → `Process Evaluator` → `Learning Agent` |
| **Docs / governance only** | Edit → `Spec Validation` (if OpenSpec touched) + link/diff check → `Code Reviewer` → `Process Evaluator` → `Learning Agent` |

## Step 4: Delegate Real Subagents with Context Firewall

1. Initialize `.harness/runs/<run-id>/state.json` (per `.harness/schemas/run-state.schema.json`) and `.harness/runs/<run-id>/metrics.json` (per `.harness/schemas/run-metrics.schema.json`).
2. Follow `.harness/agents/orchestrator.md` for model selection (`inherit` / `flash` in Antigravity; `gpt-6.1-terra` / `gpt-6.2-sol` / `gpt-6-luna` + reasoning effort in Codex).
3. For tickets touching 10–20 files, dispatch cohesive `Implementation` subagent slices (~1–3 files per slice as a soft guideline; 4–5 acceptable when tightly coupled).
4. Pass every subagent a closed **Context Packet** (never the full chat history). Run independent read-only reviewers (`Code Reviewer`, `QA Tester`, `Security Reviewer`) in parallel when possible.
5. Follow the [Orchestrator run lifecycle procedure](../../../.harness/agents/orchestrator.md#run-lifecycle) to track agents and background commands and handle retries or cancellation.
6. **Milestone summary after every stage:** Report clearly to the user: (a) what the finished stage achieved, (b) **what can be done / tested right now**, (c) for `Code Reviewer` / `Security Reviewer` findings, explain each `Blocker`/`Major` clearly (**Qué es**, **Por qué ocurre**, **Qué debería pasar**, **Qué pasa o podría pasar**, **Cómo se debe arreglar**), and (d) what comes next.

## Step 5: Bounded Retries & Escalation Ladder

1. **Attempt 1 fails** (Review/QA rejects) → send concrete findings back to `Implementation`.
2. **Attempt 2 fails** →
   - Technical/architectural blocker → escalate **once** to `Architect` for root-cause diagnosis and a surgical fix plan.
   - Business ambiguity, security decision, missing secret/env, or dependency fallback (e.g., Spring Boot `4.1.x → 4.0.5`) → **STOP and escalate directly to the human**.
3. **Fails again after Architect rescue** → **STOP immediately and escalate to the human** with trimmed error evidence and options.

## Step 6: Finish Task Gate (Zero Self-Approval)

Before declaring ANY task complete:
1. Verify deterministic gates ran and passed (`node scripts/harness/check-gates.mjs` or component checks + `openspec validate --all --strict`).
2. Confirm independent verdicts:
   - `Code Reviewer`: `APPROVED`
   - `QA Tester`: `PASS` (for any code/test/config change)
   - `Security Reviewer`: `PASS` (whenever security-relevant paths were touched)
3. Confirm required human approvals were granted for critical changes or merges.
4. Run `Process Evaluator` and `Learning Agent` (recording any new/deduplicated learnings and surfacing promotion proposals without auto-applying them).
5. Finalize `.harness/runs/<run-id>/metrics.json` honestly: record measured durations, retries, and gate results; set unavailable runtime metrics (`tokenUsage`) to `null` with `"availability": "not_exposed_by_runtime"`.
6. Apply the [Orchestrator run lifecycle closure check](../../../.harness/agents/orchestrator.md#run-lifecycle) to verify that all work started by this run has ended.
7. Present a clear, plain-language final summary ALWAYS covering: (a) **Qué agregamos y por qué** (in human terms, not only filenames), (b) **Qué puede hacer la aplicación ahora**, (c) gate results & files changed, (d) **Cómo probarlo paso a paso** (from `QA Tester`, including ready-to-run `curl.exe` terminal commands and/or Postman request details with expected visible results), and (e) any pending learning proposals and next step.
