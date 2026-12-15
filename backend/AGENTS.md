# AGENTS.md

## Repository purpose

`backend/` is the backend component of the TagsFlow AI monorepo. It owns backend technical architecture, the canonical OpenAPI contract, database schema and migrations, authentication/session integration, authorization implementation, backend security and operations, and backend source code.

The product contract is maintained in the root OpenSpec workspace, specifically the `define-tagsflow-ai-cloud-mvp` change and canonical frontend specifications. Backend technical decisions MUST derive from that contract.

## Cloud MVP boundaries

- TagsFlow AI is online-first after confirmed cloud cutover; PostgreSQL becomes the business-data source of truth.
- Offline editing, bidirectional synchronization, WebSockets/realtime collaboration, microservices, Kafka, RabbitMQ, Redis without evidence, Kubernetes, multi-region deployment, custom workflows, billing, attachments, comments, chat, public APIs, autonomous AI mutations, OpenAI/Anthropic implementation, external search, and heavy analytics are out of scope.
- The backend starts as a modular monolith for a maximum of 20 combined `ACTIVE` and relevant `INVITED`/pending memberships per workspace.
- Future changes MUST be focused capability slices. Do not create one task or change that implements the whole Cloud MVP.

## Architecture direction

- Java 17.
- Spring Boot 4.1.x target. Spring Boot 4.0.5 is permitted only after a documented compatibility-gate failure.
- Spring MVC, PostgreSQL 18.x, Spring Data JPA/Hibernate, Flyway, Maven Wrapper, Spring Modulith 2.1.x, Actuator, Micrometer, structured logging, and OpenTelemetry preparation.
- Use lightweight hexagonal architecture within the modules: domain, application, inbound adapters, and outbound adapters.
- Initial modules: `identity`, `workspace`, `project`, `workitem`, `catalog`, `insights`, `ai`, `migration`, `audit`, `shared`, and `configuration`.
- The domain MUST NOT depend on Spring, JPA, Jackson, HTTP, Keycloak, Groq, or PostgreSQL.
- `shared` contains only genuine cross-cutting primitives and MUST NOT become a business-logic dumping ground.

## API and data rules

- REST lives under `/api/v1`. The canonical OpenAPI 3.1 contract lives under `backend/`.
- Request/response DTOs, domain models, and persistence models remain separate. JPA entities MUST NEVER be exposed as API DTOs.
- Errors use RFC 9457 Problem Details with stable machine-readable error codes, `correlationId`, and validation `fieldErrors`.
- External identifiers are UUIDs; timestamps are UTC; business start/due dates use `DATE`.
- All business resource queries and mutations are workspace-scoped. Apply project access policies before returning or changing resources.
- Relevant mutations require `expectedVersion` and use optimistic locking; stale updates return 409 `RESOURCE_VERSION_CONFLICT`.
- Aggregate operations are transactional. AI accepted batches and local-data imports require idempotency boundaries.

## Identity, authorization, and security

- Keycloak owns authentication, passwords, recovery, MFA capabilities, and upstream identity providers.
- Spring Boot acts as BFF/confidential OIDC client using Authorization Code Flow with PKCE.
- React never stores access or refresh tokens. Browser authentication is represented by a Secure, HttpOnly server-side session cookie.
- TagsFlow owns workspace, role, project, invitation, and resource authorization.
- Prevent IDOR through authorized tenant-scoped queries, not post-query filtering.
- State-changing cookie-authenticated requests require CSRF protection.
- Never log, return, trace, audit, or back up credentials, raw prompts/responses, cookies, tokens, authorization codes, or provider secrets.
- Groq is the only functional Cloud MVP AI provider. User credentials are owned by users, encrypted with AES-256-GCM under an environment master key, and write-only over HTTP.

## Quality and operations

- Use JUnit 6.1.2, AssertJ, Mockito, Testcontainers with PostgreSQL (not H2), WireMock for external HTTP simulation, and Spring Modulith boundary tests.
- Document every Java class, interface, record, enum, and non-trivial method (including private helpers when helpful) with concise Javadoc (`/** ... */`) in clear, plain B2-level English explaining what it does and its role in the architecture.
- Local dependencies will use Docker Compose for PostgreSQL and Keycloak. No production secrets or personal credentials may be committed.
- Production starts with one region and one application instance. Hosting selection remains a later Phase 13 decision.
- Local development requires no paid licenses; production is not assumed permanently free.

## OpenSpec workflow

Before production implementation:

1. Read the Cloud product contract in the root OpenSpec workspace (`openspec/changes/define-tagsflow-ai-cloud-mvp` and relevant canonical specs in `openspec/specs/`).
2. Create or update one focused OpenSpec change in the root OpenSpec workspace.
3. Review proposal, design, specifications, and tasks.
4. Implement only after the focused change is approved.

Keep the product-contract hierarchy explicit:

1. Cloud MVP product contract in root OpenSpec defines what is built.
2. Backend technical definition in the root OpenSpec workspace derives from it.
3. Canonical OpenAPI under `backend/` defines the HTTP boundary.
4. Focused OpenSpec changes define implementation units.
5. Code and tests demonstrate implementation.

## Git workflow

- Follow the unified Git and branch rules in root [AGENTS.md](../AGENTS.md): keep `main` stable, use focused branches (`feat/`, `fix/`, `refactor/`, `docs/`, `chore/`), and use Conventional Commits without mixing unrelated changes.
- Review the diff and run `openspec validate --all --strict` from the repository root plus `bash ./mvnw --batch-mode verify` from `backend/` (once `pom.xml` exists) before committing.
- Never commit `.env` files, user data, backups, API keys, database dumps, or generated build output.
