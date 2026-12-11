# Architecture Overview (TagsFlow AI)

Executive architectural map for `Jalgoz/tagsflow-ai`. Load **only** the stack module you need next:
- Frontend architecture → `.harness/knowledge/architecture/frontend.md`
- Backend architecture → `.harness/knowledge/architecture/backend.md`
- Universal language-agnostic craft → `.harness/engineering-standards.md`

---

## 1. System Identity, Branches & Real Scale
- **Monorepo:** `Jalgoz/tagsflow-ai` (`frontend/`, `backend/`, `openspec/`, `docs/`, `.harness/`, `.agents/`, `.codex/`).
- **Branch policy:**
  - `main`: Full-stack Cloud MVP line (local-first frontend transitioning to PostgreSQL + Spring Boot BFF; backend Phase 2 ready in `openspec/changes/establish-backend-foundation/`).
  - `standalone`: Local-first browser app at branch root published to GitHub Pages (`https://jalgoz.github.io/tagsflow-ai/`). **Never** add backend dependencies to `standalone`.
- **Target scale (Right-Sizing Baseline):** ≤20 combined `ACTIVE` + pending `INVITED` memberships per workspace, ~50–100 initial concurrent users, single region, single backend instance, low operating cost (hosting vendor deferred to Phase 13).
- **Contract ownership hierarchy:** Root OpenSpec Cloud MVP owns product behavior → `backend/` owns technical architecture, canonical OpenAPI 3.1, data, and security → `frontend/` owns UI behavior and consumes the synchronized OpenAPI snapshot.

---

## 2. Core Security Architecture Baseline
- **Authentication vs Authorization:** Keycloak owns authentication (OIDC Authorization Code + PKCE, passwords, MFA, recovery). Spring Boot acts as confidential BFF client. TagsFlow owns workspace/project/role/invitation authorization.
- **Same-Origin & Cookies:** Production serves React and API/BFF on the same origin (Keycloak on its own auth origin). Sessions use `Secure`, `HttpOnly` server-side cookies (`SameSite` explicit) + CSRF protection on cookie-authenticated mutations. React NEVER stores access/refresh tokens.
- **IDOR Prevention:** Every business query and mutation scopes by `workspaceId` and project membership **inside the database query**, never via post-query filtering.
- **BYOK Groq Secrecy:** User-owned keys encrypted with AES-256-GCM under an env master key, write-only over HTTP, excluded from JSON backups.
- **Zero-Leak Diagnostics:** Secrets, API keys, ciphertext, tokens, cookies, auth codes, raw AI prompts, and raw AI responses MUST NEVER appear in logs, RFC 9457 responses, `AuditEvent`, Actuator, traces, metrics labels, backups, or Git commits.

---

## 3. Explicitly Avoid (Out of Scope / Over-Engineering)
- **Infra hype:** microservices, Kafka, RabbitMQ, Redis without measured evidence, Kubernetes, multi-region failover, external search, heavy analytics/warehouse, Jaeger/Tempo/OTel Collector in local Docker Compose.
- **Product exclusions:** offline editing, bidirectional sync, dual-write, WebSockets/realtime collaboration, custom roles/workflows, billing, attachments, comments, chat, mentions, automatic notifications, public APIs, autonomous AI writes, OpenAI/Anthropic runtime implementation (future-only adapters).
- **Code anti-patterns:** H2 replacing PostgreSQL in integration tests, JPA entities returned as HTTP DTOs, field `@Autowired`, framework imports inside `domain`, `localStorage`/Groq inside React UI, persisting derived progress, business logic inside `shared`, duplicate libraries in `package.json`/`pom.xml`.

---

## 4. Long-Term Evolution Radar ("Qué ver a la larga")

Keep clean seams today; introduce heavier infrastructure **only** when a measurable trigger fires:

| Future Pressure | Concrete Measurable Trigger | Clean Next Step (Zero Domain Rewrite) |
| --- | --- | --- |
| **Read latency / DB CPU** | Hot reads push p95 > 200ms or DB CPU > 70% *after* indexing/SQL tuning | Add targeted read caching (e.g., Redis) strictly for proven hot paths with explicit invalidation. |
| **Heavy async work (AI / email / audit)** | Slow external calls block HTTP threads or retry volume causes timeouts | Add a **DB-backed Transactional Outbox** + worker inside the monolith before considering a message broker. |
| **Horizontal scaling (>1 instance)** | Single instance saturates CPU/RAM or HA requires multiple replicas | Externalize BFF HTTP session store (Spring Session JDBC/Redis) behind a load balancer. |
| **Multi-provider AI** | Approved change requesting OpenAI/Anthropic alongside Groq | Implement new outbound adapter behind existing `AIProvider` port + encrypted credential type. |
| **Module contention / team growth** | One module develops sharply distinct scaling/release cadence | Extract that single Spring Modulith module along its already-verified boundary and OpenAPI contract. |
