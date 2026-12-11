---
name: qa-verification
description: >-
  Independently execute deterministic quality gates, component test suites with trimmed logs,
  scenario coverage checks, regression analysis, and a concise manual smoke-test guide.
  Use after Implementation completes a slice and before finishing any task.
---

# QA Verification & Regression Analysis

Verify real runtime evidence independently — never trust prior claims and never edit source or test files to force a pass.

## Step 1: Execute Deterministic Gates (Trimmed Logs by Default)

Run verbose commands through `node scripts/harness/run-trimmed.mjs` (or `node scripts/harness/check-gates.mjs` once available) so full output is stored in `.harness/runs/<run-id>/logs/` while only the summary + 20–30 lines around errors enter context:

- **Always:**
  - `openspec validate --all --strict`
  - `node scripts/harness/check-secrets.mjs`
- **If `frontend/` was touched:**
  - From `frontend/`: `npm run lint`, `npm run test`, `npm run build`
- **If `backend/` was touched (once `backend/pom.xml` exists):**
  - From `backend/`: `bash ./mvnw --batch-mode verify`
- **If `.harness/`, `.agents/`, `.codex/`, or `scripts/harness/` was touched:**
  - `node scripts/harness/validate-harness.mjs`

Only open the full log file on disk if the 20–30 line failure window is insufficient to identify root cause.

## Step 2: Verify QA Matrix Coverage & Detect Regressions

1. Cross-check executed tests against the `QA Planner` test matrix (happy path, negative/boundary cases, regression suites).
2. Check for anti-patterns: skipped tests (`.skip`, `@Disabled`), H2 replacing PostgreSQL, or flaky async timing (consult `.harness/learnings/testing.md`).
3. If any command or test fails, classify whether it is a **new implementation defect** or a **regression** in existing behavior, citing the exact failing file/test and trimmed stacktrace.

## Step 3: Emit Structured Verdict + Manual Smoke-Test Guide

Produce a report matching `.harness/schemas/review-report.schema.json`:
- `reviewerAgent`: `"qa-tester"`
- `verdict`: `"PASS"` (every required gate exited 0 and matrix coverage verified) or `"FAIL"` (any failed gate, regression, or missing test coverage).
- `checksRun[]`: command, status, exit code, concise evidence (and full log path if saved).
- `findings[]`: `severity`, `category`, `location`, `description`, `recommendation`, `relatedLearningId`.
- **Manual Smoke-Test Guide (3–5 steps):** whenever UI, API endpoints, or local runtime behavior changed, list **what should work** and **how the human owner can test it manually** (exact route/screen/command and expected result).
