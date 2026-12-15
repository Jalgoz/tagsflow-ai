# Security Learnings Ledger (`LRN-SEC-*`)

Curated, deduplicated lessons learned from security audits, secret scans, authorization checks, and diagnostics reviews.
Read by **Security Reviewer** and **Implementation** on security-relevant tasks. Maintained ONLY by **Learning Agent**.
Any new `Blocker` security finding triggers a human-review proposal in `.harness/learnings/proposals/` even at `occurrences = 1`.

---

## Active Learnings

### LRN-SEC-001 — Never echo secret values in error messages, logs, backups, or scanner output
- **Status:** `validated`
- **Occurrences:** `3`
- **Last Seen:** `2026-12-15`
- **Evidence Runs:** `[harness-phase-4-baseline, establish-backend-foundation-20261213, phase3-openapi-problem-details-20261215]`
- **Trigger:** Writing configuration validation, exception handlers (RFC 9457 `ProblemDetail` `instance`), logging, JSON backup exporters, or diagnostic scripts.
- **Anti-Pattern:** Logging raw API keys (`gsk_*`), cookies, tokens, raw AI prompts/responses, echoing missing/invalid secret values into exceptions or console output, or passing raw `request.getRequestURI()` into RFC 9457 `instance` without stripping Servlet matrix parameters (`;jsessionid=`, `;token=`) and redacting.
- **Rule:** Always redact sensitive values (log only safe metadata such as `correlationId`, file path, or rule name), strip Servlet matrix parameters (`;[^/]*+`) and apply `SensitiveDataRedactor` before emitting RFC 9457 `instance` URIs, and keep Groq BYOK credentials write-only over HTTP and excluded from JSON backups.
- **Verification:** `node scripts/harness/check-secrets.mjs` plus negative redaction and matrix-parameter/URI-reflection tests in `backend/` and `frontend/`.
