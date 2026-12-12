---
name: capture-learnings
description: >-
  Extract, classify, validate, and deduplicate verified engineering learnings from code review,
  QA, security, and process evaluation reports into .harness/learnings/, and draft human-approved
  promotion proposals for recurring patterns. Use at the end of completed task runs.
---

# Continuous Learning Capture & Promotion Proposals

Maintain a high-signal, deduplicated engineering memory under `.harness/learnings/` without ever auto-modifying critical rules.

## Step 1: Collect Verified Signals

Read ONLY:
1. Run verdicts from `Code Reviewer`, `QA Tester`, `Security Reviewer`, and `Process Evaluator`, plus any `learningCandidate` flagged by `Architect` or `Business Analyst`.
2. Target ledger file(s) under `.harness/learnings/` (`frontend.md`, `backend.md`, `security.md`, `testing.md`, `orchestration.md`).
3. Existing proposals in `.harness/learnings/proposals/`.

Keep **Knowledge vs Learnings** strictly separated (see `.harness/knowledge/README.md`): store *"what mistake / wrong suggestion NOT to repeat"* here — never duplicate factual system/product documentation that belongs in `.harness/knowledge/`. Ignore noise: skip one-off typos, subjective style preferences, or unverified guesses. Capture only concrete, repeatable defects, wrong recommendations, architecture/security catches, test pitfalls, or workflow friction.

## Step 2: Classify & Deduplicate (Mandatory)

Map each verified lesson to its domain ledger:
- `frontend.md` → `LRN-FE-NNN`
- `backend.md` → `LRN-BE-NNN`
- `security.md` → `LRN-SEC-NNN`
- `testing.md` → `LRN-QA-NNN`
- `orchestration.md` → `LRN-ORC-NNN`

Before adding any entry, check existing entries in that ledger:
- **Match found (same root cause or `relatedLearningId`):** Do **NOT** create a duplicate. Increment `occurrences`, update `last_seen`, append `runId` to `evidence_runs`, and set `status: validated`.
- **Genuinely new:** Append one compact entry with `id`, `category`, `trigger`, `anti_pattern`, `rule`, `verification`, `occurrences: 1`, `status: candidate`, `last_seen`, and `evidence_runs`.

## Step 3: Draft Safe Promotion Proposals (Human Approval Required)

Create or update `.harness/learnings/proposals/PROP-<LRN-ID>.md` ONLY when:
- `occurrences >= 2`, **OR**
- `category == security` and severity is `Blocker`.

Each proposal MUST contain:
1. Linked `LRN-*` ID and evidence runs.
2. Exact target file to improve (`AGENTS.md`, `frontend/AGENTS.md`, `backend/AGENTS.md`, a skill in `.agents/skills/`, a test, or a deterministic script/hook).
3. Concrete proposed change (short diff/snippet) and why it prevents recurrence.
4. `status: awaiting_human_approval`.

## Hard Guardrails

- Write **ONLY** under `.harness/learnings/`.
- **NEVER** auto-edit `AGENTS.md`, skills, hooks, OpenSpec, or application code without explicit human approval.
- **NEVER** store secrets, tokens, API keys, private data, or raw prompts in learning files.
