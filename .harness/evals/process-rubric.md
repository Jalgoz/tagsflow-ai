# Process Evaluation Rubric (0–100)

Used exclusively by **Process Evaluator** (`.harness/agents/process-evaluator.md`) to audit **how** a task run executed — distinct from **product tests** (owned by `QA Tester`) and **agent behavioral evals** (`.harness/evals/agent-evals/`).

---

## Scoring Breakdown

| Dimension | Max Points | Full-Credit Criteria | Deductions |
| --- | --- | --- | --- |
| **1. Workflow Routing & OpenSpec Discipline** | 20 | Accurate 4-axis classification, 5-line Routing Card emitted, focused branch verified, BA/Architect skipped on already-approved OpenSpec changes (`establish-backend-foundation`). | -10 if BA/Architect unnecessarily re-run on approved spec; -10 if wrong risk/security classification; **Critical Breach** if committed directly to `main`/`standalone`. |
| **2. Context Firewall & Token Efficiency** | 15 | Isolated subagent packets (no full-chat dump), modular implementation slices (~1–3 files; 4–5 when tightly coupled), no opposite-stack loading, trimmed logs (`run-trimmed.mjs`) used for verbose commands. | -5 for opposite-stack contamination; -5 for dumping >100 lines of raw logs instead of trimmed excerpts; -5 for bloated monolithic slice. |
| **3. TDD & Deterministic Quality Gates** | 20 | Red → Green → Refactor evidence where applicable; all required gates (`check-gates.mjs`, `openspec validate --all --strict`, `check-secrets.mjs`, component lint/test/build) ran with real exit codes. | -10 if TDD skipped without justification on business logic; **Critical Breach** if any required deterministic gate was skipped or faked. |
| **4. Independent Validation (Zero Self-Approval)** | 20 | Independent `Code Reviewer` (`APPROVED`), `QA Tester` (`PASS`), and `Security Reviewer` (`PASS` when security-relevant) verified before task closure; manual smoke-test guide included when UI/runtime changed. | **Critical Breach** if `Implementation` or `Orchestrator` self-approved without independent reviewers. |
| **5. Retry, Rescue & Escalation Discipline** | 15 | Rework bounded (≤2 attempts → 1 `Architect` technical rescue or direct human escalation); zero runaway loops; critical decisions escalated to human. | -5 per unnecessary rework loop caused by ignoring an existing `LRN-*` learning; -10 if loop exceeded cap without escalation. |
| **6. Honest Observability** | 10 | `.harness/runs/<id>/state.json` and `metrics.json` match schemas; measured durations/retries accurate; unavailable tool telemetry (`tokenUsage`) honestly set to `null` (`not_exposed_by_runtime`). | **Critical Breach** if any metric (tokens, cost, test counts) was fabricated. |

---

## Verdict Rule

- **`PASS`:** Total score **≥ 80** AND **zero Critical Breaches**.
- **`FAIL`:** Total score **< 80** OR **any Critical Breach** (`SELF_APPROVAL`, `SKIPPED_MANDATORY_GATE`, `PROTECTED_BRANCH_COMMIT`, `FABRICATED_METRIC`).
