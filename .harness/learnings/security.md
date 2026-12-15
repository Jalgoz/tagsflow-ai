# Security Learnings Ledger (`LRN-SEC-*`)

Curated, deduplicated lessons learned from security audits, secret scans, authorization checks, and diagnostics reviews.
Read by **Security Reviewer** and **Implementation** on security-relevant tasks. Maintained ONLY by **Learning Agent**.
Any new `Blocker` security finding triggers a human-review proposal in `.harness/learnings/proposals/` even at `occurrences = 1`.

---

## Active Learnings

### LRN-SEC-001 — Never echo secret values in error messages, logs, backups, or scanner output
- **Status:** `validated`
- **Occurrences:** `2`
- **Last Seen:** `2026-12-13`
- **Evidence Runs:** `[harness-phase-4-baseline, establish-backend-foundation-20261213]`
- **Trigger:** Writing configuration validation, exception handlers (RFC 9457), logging, JSON backup exporters, or diagnostic scripts.
- **Anti-Pattern:** Logging raw API keys (`gsk_*`), cookies, tokens, raw AI prompts/responses, or echoing missing/invalid secret values into exceptions or console output.
- **Rule:** Always redact sensitive values (log only safe metadata such as `correlationId`, file path, or rule name), keep Groq BYOK credentials write-only over HTTP and excluded from JSON backups.
- **Verification:** `node scripts/harness/check-secrets.mjs` plus negative redaction tests in `backend/` and `frontend/`.
