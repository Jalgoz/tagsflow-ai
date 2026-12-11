---
name: context-loading
description: >-
  Load the minimal progressive context required for a specific agent role and task using
  .harness/context-map.md, and maintain context hygiene by detecting stale pointers or drift.
  Use before starting any planning, implementation, review, or verification step.
---

# Context Loading & Maintenance

Load ONLY the tiers required by `.harness/context-map.md` to protect token budgets and prevent cross-stack contamination.

## Step 1: Identify Role, Component, and Active Change

Confirm from the Orchestrator brief (or inspect via `git status` + `openspec list --json`):
- **Role:** `orchestrator` | `business-analyst` | `architect` | `qa-planner` | `implementation` | `code-reviewer` | `qa-tester` | `security-reviewer` | `process-evaluator` | `learning-agent`
- **Component:** `frontend` | `backend` | `shared-contract` | `openspec` | `harness`
- **Active OpenSpec Change:** `<change-name>` or `none`

## Step 2: Assemble the Minimal Context Packet

Read `.harness/context-map.md` and load strictly the matching tiers:

1. **T1 (Permanent Rules):** Root `AGENTS.md` + **only** the matching component file (`frontend/AGENTS.md` OR `backend/AGENTS.md`; load both ONLY for `shared-contract`).
2. **T2 (Product Knowledge):** Only the specific canonical spec(s) in `openspec/specs/<capability>/spec.md` touched by the task. Never bulk-read all canonical specs.
3. **T3 (Architecture & Decisions):** `docs/monorepo.md` and relevant `design.md` only when designing, analyzing impact, or reviewing architecture.
4. **T4 (Active Specification):** Only the active change's relevant files under `openspec/changes/<active-change>/`.
5. **T5 (Stack References):** Load `references/frontend-*.md` OR `references/backend-*.md` matching the component — never the opposite stack.
6. **T6 (Curated Learnings):** Load ONLY the matching domain file(s) under `.harness/learnings/` (`frontend.md`, `backend.md`, `security.md`, `testing.md`, `orchestration.md`).
7. **T7 (Operational Context):** `git diff`, active task slice paths (and line ranges when provided), and trimmed logs.

## Step 3: Enforce the Context Firewall

- Never pass full parent chat history to isolated subagents.
- Never pass `Implementation`'s internal reasoning to `Code Reviewer`, `QA Tester`, or `Security Reviewer`.
- Never open whole unrelated files when exact target paths or line ranges are already provided.

## Step 4: Context Maintenance Check (Light Hygiene)

While loading context, if you observe:
- A broken file path or renamed OpenSpec spec referenced in `.harness/context-map.md` or a skill,
- Duplicated business rules creeping into `AGENTS.md` or skills instead of pointing to `openspec/specs/`, or
- Stale references to removed folders (`.opencode/`, `.agent/`),

report it concisely in your handoff (or to `Learning Agent`) so the context map stays accurate without silent drift.
