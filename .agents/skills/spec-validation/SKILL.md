---
name: spec-validation
description: >-
  Validate OpenSpec artifacts deterministically and verify traceability against canonical TagsFlow AI
  specifications and the Cloud MVP contract. Use before human approval of new specs, before resuming
  an approved change (such as establish-backend-foundation), and before finishing tasks.
---

# OpenSpec & Traceability Validation

Verify that OpenSpec artifacts are structurally valid, free of contradictions, and aligned with approved repository boundaries. Compatible with OpenSpec CLI 1.3.x and 2.3+.

## Step 1: Deterministic CLI Validation

Run from the repository root:

```bash
openspec validate --all --strict
```

If targeting one active change, also inspect its artifact status:

```bash
openspec status --change "<change-name>" --json
```

**Gate rule:** Any validation failure is a hard `Blocker` — do not proceed to implementation until fixed.

## Step 2: Semantic & Contract Traceability Check

Verify briefly (without bulk-loading unrelated specs):
1. **Contract hierarchy preserved:**
   - Cloud product contract (`openspec/changes/define-tagsflow-ai-cloud-mvp` / canonical specs) owns product behavior.
   - `backend/` owns technical architecture, canonical OpenAPI 3.1, data, and security.
   - `frontend/` owns UI behavior and consumes the OpenAPI snapshot.
2. **No silent contradictions:** check that the active change does not violate core invariants (≤20 workspace memberships, `OWNER` invariant, derived progress, one-level subtasks, Global Kanban status-only rule, AES-256-GCM BYOK secrecy, approved backend dependency matrix).
3. **Scope discipline:** verify `proposal.md` states explicit **Invariantes** and **Exclusiones (Non-Goals)** and `design.md` does not smuggle out-of-scope features or unapproved dependencies.
4. **Approved-change fast-path check:** when resuming an existing approved change (such as `establish-backend-foundation`), confirm all planning artifacts (`proposal`, `design`, `specs`, `tasks`) are already `done` so `Orchestrator` safely skips `Business Analyst` and `Architect`.

## Output

Return a short validation result:
- CLI command output (`N passed, 0 failed`)
- OpenSpec readiness (`ready_for_implementation` | `needs_human_approval` | `blocked`)
- Any traceability or scope findings (concise **What / Why / How to fix**).
