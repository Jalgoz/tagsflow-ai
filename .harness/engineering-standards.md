# Universal Engineering Standards (Single Source of Truth)

Portable, language-agnostic software engineering principles applied by **Architect**, **Implementation**, and **Code Reviewer** across all stacks (TypeScript, Java, Python, Go, etc.) and reusable in other projects.

Stack-specific rules live in `frontend/AGENTS.md`, `backend/AGENTS.md`, and skill `references/`. Never duplicate these universal rules across multiple files — point here instead.

---

## 1. SOLID & Dependency Inversion (DIP)
- **Single Responsibility (SRP):** Every class, module, component, and function owns one cohesive responsibility. Split files or methods that mix UI, orchestration, persistence, or business rules.
- **Open/Closed (OCP):** Extend behavior via clear abstractions/configuration where real variation exists (e.g., repository ports, AI providers, Kanban column config) without breaking existing callers.
- **Liskov & Interface Segregation (LSP / ISP):** Keep interfaces small, focused, and strictly honored by every implementation.
- **Dependency Inversion (DIP):** High-level domain/business logic MUST depend on abstractions (ports/interfaces), never on concrete frameworks, databases, storage APIs, or external HTTP clients. Prefer explicit dependency injection (constructor injection / provider context) over hidden singletons.

## 2. Pragmatic Design Patterns (No Pattern Abuse)
- Propose and apply standard design patterns (**Ports & Adapters**, **Repository**, **Strategy**, **Factory**, **Builder**, **Facade**) **only** when they clearly simplify real complexity, isolate a volatile boundary, or improve testability.
- **Forbidden:** adding abstraction layers, generic factories, or enterprise patterns for single-use trivial logic where a plain function or simple class is clearer.

## 3. Reuse Before Reinventing (DRY with Judgment)
- **Check existing code first:** Before creating a new helper, hook, mapper, validator, or service, search the codebase (`shared/`, `domain/`, `application/`, `presentation/feedback/`, or existing module utilities) to see if an existing utility already solves the problem.
- **Extract reusable logic thoughtfully:** If non-trivial logic is duplicated in 2+ places or is clearly cross-cutting, extract it into a named, testable reusable helper/hook/method. Do NOT prematurely abstract one-off code with unrelated future guesses.

## 4. Zero Hardcoded Literals (Magic Strings & Magic Numbers)
- Do NOT scatter hardcoded status strings, route paths, error codes, limits, timeouts, storage keys, or repeated literals across logic.
- Centralize them in named constants, enums, or typed configuration modules (e.g., `frontend/src/shared/constants/` or dedicated Java enums/constants/config properties).

## 5. Immutability & Controlled State
- **Never mutate global state** or module-level shared variables as a hidden side effect.
- **Never mutate input parameters** (objects, arrays, collections) passed into functions or components; return new values/copies or encapsulate state transitions explicitly inside domain aggregates.
- Keep domain calculations pure and deterministic (no hidden wall-clock or random calls without injected clocks/providers).

## 6. Strict Typing, Explicit Contracts & Clear Documentation
- Use strict, explicit types for all inputs, outputs, domain entities, and public interfaces (zero `any` in TypeScript, zero raw/untyped collections in Java).
- Validate untrusted external data at the system boundary (Zod, Bean Validation, OpenAPI schemas) and convert it into strongly typed internal models immediately.
- **Document classes and methods clearly:** Every production class, interface, record, enum, and non-trivial method/function MUST include concise Javadoc/JSDoc (`/** ... */`) in clear, plain B2-level English explaining its responsibility and behavior so any developer can immediately understand what each unit does. All code comments MUST be written in English.

## 7. Zero Duplicate Libraries & Lean Dependencies
- **Audit existing manifests first:** Before adding or recommending any library, check `package.json`, `pom.xml`, or the project's dependency manifest.
- **Never introduce duplicate capabilities** (e.g., two HTTP clients, two date libraries, two validation libraries, two charting/table packages) unless executing an explicit, approved migration.
- Prefer standard language/platform features when a tiny utility avoids adding a third-party dependency.

## 8. Right-Sized Scalability & Observability
- **Scalability:** Design cleanly for the **actual target scale** with low operational cost, while keeping clean seams (ports, module boundaries, stateless request paths) so scaling later requires minimal rework. Always name the concrete trigger that would justify adding caching, queues, or extra infrastructure.
- **Observability:** Include structured logs, correlation IDs, health checks, and key operational metrics where valuable for diagnosing real production issues — while strictly redacting secrets, tokens, cookies, credentials, and raw private payloads.

## 9. Architecture & System Design Lessons (Portable)
- **Explicit Boundaries Over Implicit Coupling:** Modules communicate through narrow, well-named public interfaces/ports, never by reaching into another module's internal tables, state, or private helpers.
- **Separate Models by Responsibility:** Never let persistence models leak directly as public API contracts or UI state. Keep transport DTOs, domain models, and persistence entities cleanly separated so schema changes do not break external contracts.
- **Fail Fast & Fail Safely:** Validate inputs and required configuration/secrets at the boundary before executing business logic. Missing critical configuration MUST abort safely with a clear, secret-free error rather than degrading silently into insecure defaults.
- **Design for Concurrency & Retries:** Any state-changing operation exposed to concurrent users or network retries should define explicit concurrency protection (e.g., version checks / optimistic locking) and idempotency keys where duplicate writes would corrupt data.
- **Testability as an Architecture Metric:** If a business rule cannot be unit-tested without booting a UI framework, web server, or database, the boundary is leaking — push side effects out behind a port.
- **Reversibility & Blast Radius:** Prefer small, incremental, reversible changes with clear rollback paths over big-bang rewrites.

