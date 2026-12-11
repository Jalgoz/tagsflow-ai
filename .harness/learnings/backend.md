# Backend Learnings Ledger (`LRN-BE-*`)

Curated, deduplicated lessons learned from backend implementation, Spring Modulith checks, API contracts, and PostgreSQL integration tests.
Read by **Implementation** and **Code Reviewer** before working on `backend/`. Maintained ONLY by **Learning Agent**.

---

## Active Learnings

### LRN-BE-001 — Respect the Spring Boot 4.1.x compatibility gate without silent fallbacks
- **Status:** `validated`
- **Occurrences:** `1`
- **Last Seen:** `2026-12-10`
- **Evidence Runs:** `[establish-backend-foundation-baseline]`
- **Trigger:** Declaring or updating Maven dependencies in `backend/pom.xml`.
- **Anti-Pattern:** Silently downgrading Spring Boot `4.1.x` to `4.0.5` or swapping dependency versions when encountering a build or starter conflict.
- **Rule:** Treat the approved dependency matrix as a hard gate. If `4.1.x` fails reproducibly, record safe evidence, STOP, and escalate to `Architect` + human for an explicit documented fallback decision.
- **Verification:** Compatibility-gate test output and `pom.xml` diff checked by `Code Reviewer` and `QA Tester`.
