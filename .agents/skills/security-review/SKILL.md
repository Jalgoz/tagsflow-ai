---
name: security-review
description: >-
  Perform an independent adversarial security audit of TagsFlow AI changes covering IDOR/tenant
  isolation, Keycloak BFF/PKCE session & CSRF boundaries, AES-256-GCM BYOK Groq secrets,
  zero-leak diagnostics, and input/concurrency protections. Use on any security-relevant diff.
---

# Independent Security Review

Audit diffs with an adversarial mindset in **strict read-only mode**. Never edit code and never echo real secret values in reports.

## Step 1: Load Security Context

Read ONLY:
1. `git diff` and touched security-relevant files (auth, authorization, persistence queries, endpoints, crypto, config, Docker, CI, Actuator/logging, backups/migration, dependencies).
2. Relevant security constraints in `backend/AGENTS.md` / `frontend/AGENTS.md`, `openspec/changes/define-tagsflow-ai-cloud-mvp/specs/cloud-ai-byok/spec.md`, and security sections of `cloud-mvp-contract/spec.md`.
3. `.harness/learnings/security.md`.

## Step 2: Run Adversarial Audit Checklist

1. **Tenant Isolation & IDOR Prevention**
   - Every business query/mutation scopes by `workspaceId` and project access policy inside the database query — never post-query filtering in memory.
   - Workspace capacity invariant (≤20 combined `ACTIVE` + pending `INVITED`) and `OWNER` invariant cannot be bypassed by direct ID manipulation or race conditions.
2. **Authentication, Session & CSRF (BFF)**
   - React NEVER stores access or refresh tokens (`localStorage`, `sessionStorage`, or client state).
   - Server-side session cookies use `Secure` and `HttpOnly`; state-changing cookie-authenticated requests enforce CSRF protection.
   - Keycloak handles authentication; TagsFlow handles workspace/project/role authorization.
3. **Secrets, BYOK Encryption & Zero-Leak Diagnostics**
   - User-owned Groq keys use AES-256-GCM under an env master key and remain **write-only over HTTP**.
   - Local JSON backups exclude the Groq API key.
   - Zero leakage of API keys (`gsk_*`), tokens, cookies, authorization codes, master keys, raw AI prompts, or raw AI responses in logs, stacktraces, RFC 9457 Problem Details, Actuator, OpenTelemetry traces, audit events, or Git commits.
   - Missing required secrets fail safely without echoing sensitive values.
4. **Validation, Concurrency & Supply Chain**
   - Strict boundary validation (Zod / Bean Validation); never execute or persist unreviewed AI mutations.
   - `expectedVersion` optimistic locking on relevant mutations; `Idempotency-Key` on AI accepted batches and local-data imports.
   - No `.env` files, private dumps, or unapproved dependencies committed.

## Step 3: Emit Structured Security Verdict

Produce a report matching `.harness/schemas/review-report.schema.json`:
- `reviewerAgent`: `"security-reviewer"`
- `verdict`: `"PASS"` or `"BLOCKED"` (any `Blocker` or `Major` finding MUST emit `"BLOCKED"`).
- `findings[]`: `severity`, `category` (`IDOR` | `AUTH_BFF` | `CSRF` | `BYOK_CRYPTO` | `SECRET_LEAK` | `VALIDATION` | `CONCURRENCY` | `SUPPLY_CHAIN`), `location`, `description`, `recommendation`, `relatedLearningId`.
- Explicitly state whether **Human Approval** is required before merge.
