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

### LRN-BE-002 — Use Maven Wrapper with LF endings, Git Bash (not WSL `bash`), and non-hanging Windows HTTP checks
- **Status:** `candidate`
- **Occurrences:** `1`
- **Last Seen:** `2026-12-13`
- **Evidence Runs:** `[establish-backend-foundation-20261213]`
- **Trigger:** Running backend Maven builds, shell init scripts, or HTTP smoke/health checks on Windows hosts (`backend/`).
- **Anti-Pattern:** Invoking global `mvn` (`C:\maven` fails with `NoClassDefFoundError: org/codehaus/plexus/util/Os`), relying on bare `bash` on `PATH` (resolves to broken WSL `C:\WINDOWS\system32\bash.exe`), leaving CRLF endings on `mvnw` or shell init scripts, or calling `Invoke-WebRequest` without `-UseBasicParsing` and `NotificationTimeoutSeconds`.
- **Rule:** Always invoke Maven Wrapper (`.\mvnw.cmd --batch-mode` in PowerShell or `"C:\Program Files\Git\bin\bash.exe" ./mvnw --batch-mode`), enforce LF line endings on `mvnw` and shell init scripts, and use `curl.exe -fsS --max-time <sec>` (or `Invoke-WebRequest -UseBasicParsing -TimeoutSec <sec>`) with `NotificationTimeoutSeconds` set on `run_command`.
- **Verification:** `backend/` build/verify commands run via `mvnw.cmd` or Git Bash `./mvnw --batch-mode` with LF-normalized scripts, and HTTP checks terminate within bounded timeouts.

### LRN-BE-003 — Avoid overlapping/recursive Java regexes and regex-only nested JSON redaction on logging hot paths
- **Status:** `candidate`
- **Occurrences:** `1`
- **Last Seen:** `2026-12-13`
- **Evidence Runs:** `[establish-backend-foundation-20261213]`
- **Trigger:** Implementing Java regex matchers or sensitive-data redactors on logging, exception, or diagnostic hot paths (e.g., `SensitiveDataRedactor`).
- **Anti-Pattern:** Writing overlapping or recursive escape alternations (e.g., `((?:\\.|(?!\\2).)*)`) or relying on regex-only heuristics to redact nested or multiline JSON containers (`{...}` / `[...]`), risking ReDoS, JVM `StackOverflowError`, and multiline/sibling leaks.
- **Rule:** Always use disjoint possessive patterns (`*+`, `++`) for flat tokens/quotes and an iterative `O(n)` / `O(1)`-stack bracket-depth scanner for nested or multiline JSON containers.
- **Verification:** Unit tests covering deeply nested escapes and long inputs (no `StackOverflowError`/ReDoS), multiline pretty-printed JSON containers, and `[REDACTED]` idempotency verified by `Code Reviewer` and `Security Reviewer`.
