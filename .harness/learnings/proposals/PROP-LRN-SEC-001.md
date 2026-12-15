# Promotion Proposal: `PROP-LRN-SEC-001`

- **Status:** `awaiting_human_approval`
- **Source Learning:** `LRN-SEC-001` (`occurrences: 2`, `status: validated`)
- **Evidence Runs:** `harness-phase-4-baseline`, `establish-backend-foundation-20261213`
- **Target File:** `.agents/skills/security-review/SKILL.md` (with optional companion note in `.agents/skills/tdd-implementation/references/backend-spring.md`)

## Rationale

In `establish-backend-foundation-20261213`, `Security Reviewer` blocked three consecutive review passes due to redaction bypasses on:
1. Prefixed and acronym/camelCase secret keys (e.g., `groqApiKey`, `xApiKey`, prefixed AI payload headers).
2. JSON array/object container values (`{...}` / `[...]`) matched by `SECRET_KEY_MATCHER` and multiline pretty-printed JSON payloads.
3. Regex `StackOverflowError` / ReDoS hazards and `[REDACTED]` idempotency edge cases.

This triggered a 3-attempt rework loop requiring Architect Rescue (`-5` in Process Evaluation). Promoting explicit adversarial redaction checks into `.agents/skills/security-review/SKILL.md` ensures both early review detection and pre-review test coverage.

## Proposed Addition to `.agents/skills/security-review/SKILL.md`

```markdown
### Diagnostic & Log Redaction Verification Checklist (`LRN-SEC-001`)
When reviewing redactors, exception handlers, or diagnostic sanitizers:
- Verify coverage for prefixed, acronym, and camelCase secret keys (not just exact snake_case/UPPER_CASE names).
- Verify redaction of JSON object (`{...}`) and array (`[...]`) container values, including multiline pretty-printed JSON and nested AI request/response payloads.
- Verify scanner/redactor implementation avoids recursive/overlapping regex escape alternations (no `StackOverflowError` / ReDoS on long or deeply escaped strings; prefer disjoint possessive quantifiers and an iterative `O(n)`/`O(1)`-stack bracket-depth scanner).
- Verify `[REDACTED]` idempotency and anti-bypass behavior (e.g., crafted `[REDACTED]` prefixes cannot shield trailing unredacted secrets).
```

## Expected Prevention Impact

Eliminates multi-round security review rework loops on diagnostic/redaction features by codifying container, key-naming, ReDoS, and idempotency checks upfront.
