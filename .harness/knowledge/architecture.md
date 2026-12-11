# TagsFlow AI — Project Architecture Knowledge Base

This is the **living architectural memory** of `Jalgoz/tagsflow-ai` — distinct from:
- `.harness/engineering-standards.md` (universal, language-agnostic principles portable to any project),
- `.harness/learnings/*.md` (mistakes caught and deduplicated from real runs), and
- `openspec/` (formal product/change contracts and detailed `design.md` per change).

**Ownership:** Read by **Architect** (before every design or escalation), **Codebase Investigator** (for system Q&A), **Code Reviewer**, and **Security Reviewer**. Updated concisely by **Architect** whenever a new architectural OpenSpec change is approved so this map never drifts.

---

## 1. System Identity, Branches & Real Target Scale

- **Repository:** Primary monorepo `Jalgoz/tagsflow-ai` (`frontend/`, `backend/`, `openspec/`, `docs/`, `.harness/`, `.agents/`, `.codex/`).
- **Branches:**
  - `main`: Full-stack Cloud MVP line (currently local-first frontend transitioning to PostgreSQL + Spring Boot BFF; backend Phase 2 `establish-backend-foundation` ready to implement).
  - `standalone`: Preserves the local-first browser app at branch root for GitHub Pages (`https://jalgoz.github.io/tagsflow-ai/`). **Never** introduce backend dependencies on `standalone`.
- **Real Target Scale (Right-Sizing Baseline):**
  - ≤20 combined `ACTIVE` + pending `INVITED` memberships per workspace.
  - ~50–100 initial concurrent users.
  - Single region, single backend instance, low operating cost (hosting vendor deferred to Phase 13).
  - Online-first after Cloud cutover (PostgreSQL becomes business-data source of truth).

---

## 2. Adopted Architectural Patterns (What We Use & Why)

| Area | Adopted Pattern | Why It Fits TagsFlow AI |
| --- | --- | --- |
| **Frontend (`frontend/`)** | **Ports & Adapters (4 layers):** `presentation → application → domain ← infrastructure` | Isolates React/UI from `localStorage` (`tagsflow_ai_db_v1`) and `GroqAIProvider` so swapping to `Http*Repository` + `BackendAIProvider` requires zero domain rewrites. |
| **Frontend State** | **TanStack Query** (async business data) + **Zustand** (global UI state only) + local React state | Prevents duplicating server/business entities in client stores and keeps cache invalidation predictable. |
| **Backend (`backend/`)** | **Spring Boot Modular Monolith (11 Spring Modulith modules)** with lightweight hexagonal seams (`domain`, `application`, `adapter.in`, `adapter.out`) | Delivers transactional simplicity and low cost today while enforcing hard module boundaries (Spring Modulith + ArchUnit) so modules stay cleanly separable later. |
| **API Boundary** | **Contract-First REST `/api/v1` (OpenAPI 3.1)** + **RFC 9457 Problem Details** (`code`, `correlationId`, `fieldErrors`) | `backend/` owns the canonical OpenAPI contract; `frontend/` consumes a synchronized snapshot. HTTP DTOs, domain models, and JPA entities stay strictly separated. |
| **Consistency & Concurrency** | **Transactional aggregates**, **Optimistic Locking** (`expectedVersion` → `409 RESOURCE_VERSION_CONFLICT`), and **`Idempotency-Key`** (AI accepted batches & local-data migration) | Prevents lost updates and duplicate writes on network retries without distributed locks. |
| **Identity & Session** | **Keycloak OIDC (Authorization Code + PKCE)** with **Spring Boot BFF** (`Secure`/`HttpOnly` session cookies + CSRF) | React never stores access/refresh tokens; Keycloak owns authentication while TagsFlow owns workspace/project/role authorization. |
| **AI Provider Integration** | **Provider-Neutral `AIProvider` Port** (Groq first) + **Structured JSON validated with Zod / schemas** + **Human Review before AI mutations** | Prevents untrusted LLM output from silently mutating user projects and enables future providers behind the same port. |

### Named Backend Modules (`backend/`)
`identity`, `workspace`, `project`, `workitem`, `catalog`, `insights`, `ai`, `migration`, `audit`, `shared` *(open module — cross-cutting primitives only)*, `configuration`.

---

## 3. Technology Radar: What to Use vs What to Avoid

### ✅ Approved & Adopted
- **Frontend:** React 19.2.x, TypeScript 6.0.x (strict), Vite 8.0.x, React Router 7.15.x, Tailwind CSS 4.3.x, TanStack Query 5, Zustand 5, React Hook Form + Zod 4, dnd-kit, Recharts 3, Vitest + React Testing Library.
- **Backend (Compatibility Gate Matrix):** Java 17, Maven Wrapper (`./mvnw`), Spring Boot `4.1.x` target (`4.0.5` ONLY via documented compatibility-gate fallback), Spring Modulith `2.1.x` (aligned with Boot), Spring MVC, Spring Data JPA / Hibernate, PostgreSQL `18.x`, Flyway, Keycloak `26.7.x`, `springdoc-openapi` `3.0.3` (or compatible patch), OpenAPI `3.1`, Jackson `3`, JUnit `6.1.2`, AssertJ, Mockito, **PostgreSQL Testcontainers**, WireMock, ArchUnit, Actuator + Micrometer + structured logging.
- **Patterns Worth Suggesting (only when justified by real complexity):** Repository Port, Adapter, Strategy (e.g., AI providers, import mappers), Factory / Builder (complex domain aggregates & test fixtures), Facade (cross-module public API).

### ❌ Explicitly Avoid (Out of Scope or Anti-Patterns)
- **Infrastructure Over-Engineering:** microservices, Kafka, RabbitMQ, Redis without measured latency/load evidence, Kubernetes, multi-region deployment, external search engines, heavy analytics pipelines, Jaeger/Tempo/OTel Collector containers in local dev.
- **Product Scope Creep (Cloud MVP Exclusions):** offline editing, bidirectional sync, WebSockets/realtime collaboration, custom Kanban workflows, billing, file attachments, comments, chat, public APIs, autonomous AI mutations, OpenAI/Anthropic runtime implementation (future-only adapters).
- **Code & Architecture Anti-Patterns:** H2 substituting PostgreSQL in integration tests, JPA entities returned as HTTP DTOs, field `@Autowired` injection, Spring/JPA/Jackson imports inside `domain`, `localStorage`/Groq calls inside React components, tokens stored in browser storage, persisting derived metrics (like project progress), dumping business logic into `shared`, duplicate libraries in `package.json`/`pom.xml`.

---

## 4. Security Architecture Baseline

- **Tenant Isolation (IDOR Prevention):** Every business query and mutation filters by `workspaceId` and project access policy **inside the database query**, never post-query in memory.
- **Workspace Invariants:** Max 20 combined `ACTIVE` + pending `INVITED` memberships; every workspace always retains at least one `OWNER`.
- **Auth & CSRF:** Same-origin frontend + API deployment; `Secure`, `HttpOnly` server-side session cookies; CSRF protection on all cookie-authenticated state-changing requests.
- **BYOK Groq Secrecy:** User-owned keys encrypted with **AES-256-GCM** under an environment master key, **write-only over HTTP**, excluded from local JSON backups.
- **Zero-Leak Diagnostics:** Secrets, API keys, tokens, cookies, auth codes, raw AI prompts, and raw AI responses MUST NEVER appear in logs, RFC 9457 responses, Actuator, traces, audit records, or Git commits. Missing required secrets MUST fail fast and safely.

---

## 5. Long-Term Evolution Radar ("Qué ver a la larga")

Always design clean seams today, and introduce heavier infrastructure **only when a concrete measurable trigger fires**:

| Future Pressure | Concrete Trigger Signal | Clean Evolution Step (Without Rewriting Domain) |
| --- | --- | --- |
| **Read latency / DB CPU** | Repeated hot read queries pushing p95 latency > 200ms or DB CPU > 70% after proper indexing | Optimize SQL/indexes first; add targeted read caching (e.g., Redis) strictly for proven hot paths with explicit invalidation. |
| **Heavy async work (AI / email / audit)** | Slow external calls blocking HTTP threads or retry volume causing user timeouts | Introduce a **DB-backed Transactional Outbox** + scheduled worker inside the monolith before evaluating any external message broker. |
| **Horizontal scaling (>1 backend instance)** | Single instance saturating CPU/RAM under sustained concurrency or HA requirement | Externalize BFF HTTP session store (Spring Session JDBC/Redis) so stateless backend instances scale horizontally behind a load balancer. |
| **Multi-provider AI demand** | Approved product change requesting OpenAI or Anthropic alongside Groq | Add new outbound adapter implementing the existing `AIProvider` port + encrypted credential type — zero domain/UI rewrite. |
| **Module contention / team growth** | One module (e.g., `ai` or `insights`) develops sharply different scaling or deployment cadence | Extract that single Spring Modulith module along its already-verified boundary and OpenAPI contract. |

---

## 6. Authoritative References (Do Not Duplicate Here)
- Product Cloud Contract: `openspec/changes/define-tagsflow-ai-cloud-mvp/`
- Implemented Local-First Specs: `openspec/specs/`
- Backend Phase 2 Foundation: `openspec/changes/establish-backend-foundation/`
- Monorepo & Pages Policy: `docs/monorepo.md`
- Universal Craft Principles: `.harness/engineering-standards.md`
