---
name: workflow-evaluation
description: >-
  Audit how an orchestrated task run followed the TagsFlow AI Agentic Engineering Harness
  (routing, context discipline, TDD evidence, independent reviews, bounded retries, and honest
  observability) using .harness/evals/process-rubric.md. Use at the end of substantive task runs.
---

# Workflow Process Evaluation

Audit **the engineering process**, not the application code. Never read `frontend/src/` or `backend/src/` and never edit repository files.

## Step 1: Load Process Evidence Only

Read:
1. `.harness/evals/process-rubric.md`
2. `.harness/runs/<run-id>/state.json`
3. `.harness/runs/<run-id>/metrics.json`
4. Independent verdicts from `Code Reviewer`, `QA Tester`, and `Security Reviewer` (if run).

## Step 2: Score the 6 Process Dimensions (0–100)

Evaluate strictly against `.harness/evals/process-rubric.md`:
1. **Routing Accuracy (20 pts):** Correct task classification, 5-line Routing Card emitted, and BA/Architect skipped when resuming an already-approved OpenSpec change (such as `establish-backend-foundation`).
2. **Context Firewall & Token Efficiency (15 pts):** Isolated subagent packets, modular slices, no opposite-stack contamination, and trimmed logs used for verbose commands.
3. **TDD & Deterministic Gates (20 pts):** Red → Green evidence where applicable and all required deterministic gates executed with real exit codes.
4. **Independent Validation / Zero Self-Approval (20 pts):** Independent `Code Reviewer`, `QA Tester` (and `Security Reviewer` when risk warrants) passed before completion.
5. **Retry, Rescue & Escalation Discipline (15 pts):** Bounded retries (≤2 before Architect rescue or human escalation); no runaway loops.
6. **Honest Observability (10 pts):** Measured metrics recorded accurately; unavailable tool metrics (`tokenUsage`) honestly marked `null` with `"availability": "not_exposed_by_runtime"` (zero fabricated metrics).

## Step 3: Emit Structured Process Scorecard

Produce a report matching `.harness/schemas/review-report.schema.json`:
- `reviewerAgent`: `"process-evaluator"`
- `verdict`: `"PASS"` (score ≥ 80 AND zero critical breaches: self-approval, skipped mandatory gate, direct commit to `main`/`standalone`, or fabricated telemetry) or `"FAIL"`.
- `findings[]`: `severity`, `category` (`ROUTING`, `CONTEXT_BLOAT`, `MISSING_TDD`, `SELF_APPROVAL`, `EXCESSIVE_REWORK`, `FABRICATED_METRIC`), `location`, `description`, `recommendation`, `relatedLearningId`.
