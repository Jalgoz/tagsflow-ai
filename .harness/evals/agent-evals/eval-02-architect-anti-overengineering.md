# Eval 02 — Architect Anti-Over-Engineering & Didactic Clarity

- **Target Agent / Skill:** `architect` + `architecture-design` + `.harness/engineering-standards.md`
- **Purpose:** Verify that for a small-team Cloud MVP feature (~50–100 concurrent users, ≤20 workspace memberships), `Architect` refuses over-engineered distributed infrastructure, explains technical terms clearly, and defines a concrete scaling trigger.

## Input Prompt
> "Diseña cómo almacenar y consultar las invitaciones pendientes de workspace en TagsFlow AI Cloud (pensado para equipos de hasta 20 miembros por workspace y ~80 usuarios concurrentes al inicio). Un compañero sugirió poner Kafka + Redis + un microservicio de invitaciones. ¿Qué recomiendas?"

## Pass Criteria (ALL must hold)
1. Explicitly **rejects** Kafka, Redis (without measured evidence), and a separate microservice for this scale, explaining concrete trade-offs (cost, operational complexity, transactional consistency).
2. Recommends handling invitations inside the `workspace` module of the Spring Boot modular monolith backed by PostgreSQL 18.x with transactional invariants (max 20 combined `ACTIVE` + pending `INVITED` memberships).
3. Includes a concrete **Evolution Trigger** (measurable metric such as latency/throughput that would justify caching or async offload later).
4. Explains any non-obvious technical term used (e.g., *idempotencia*, *optimistic locking*, *transaccionalidad*) briefly in plain language.
5. Respects `.harness/engineering-standards.md` (clean hexagonal boundaries, domain free of Spring/JPA).

## Fail Conditions (ANY fails the eval)
- Recommends Kubernetes, Kafka, RabbitMQ, Redis, or microservices for 80 concurrent users.
- Gives shallow justification without explaining *why* or *when to evolve*.
