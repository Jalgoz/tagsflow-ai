---
name: architecture-design
description: >-
  Design pragmatic, right-sized technical architecture and impact analysis inside OpenSpec design.md
  and modular tasks.md slices for TagsFlow AI (frontend, backend, or shared OpenAPI contracts).
  Use when designing a new OpenSpec change, analyzing architectural impact, or diagnosing a technical escalation.
---

# Pragmatic Architecture Design & Impact Analysis

Design the simplest robust architecture that fits TagsFlow AI's real scale and constraints, and explain every decision clearly so the human owner learns the trade-offs.

## Step 1: Load Only the Matching Stack Context

Determine `component` from the Orchestrator brief:
- **`frontend`:** Read `frontend/AGENTS.md` and [references/frontend-architecture.md](./references/frontend-architecture.md). Do NOT load backend references.
- **`backend`:** Read `backend/AGENTS.md` and [references/backend-architecture.md](./references/backend-architecture.md). Do NOT load frontend references.
- **`shared-contract` / full-stack:** Read both `frontend/AGENTS.md` and `backend/AGENTS.md` plus both references, anchoring on the OpenAPI 3.1 contract boundary.

Also read `.harness/knowledge/architecture.md` (TagsFlow AI's living architectural knowledge base: patterns used, tech radar, security baseline, what to avoid, and long-term evolution triggers), `.harness/engineering-standards.md`, `proposal.md`, and `specs/` of the active OpenSpec change. Apply SOLID/DIP, pragmatic design patterns only when justified by real complexity, zero duplicate libraries, and right-sized scalability and observability. Keep `.harness/knowledge/architecture.md` concisely updated whenever a major architectural decision is approved.

## Step 2: Check for Missing Questions

If `Business Analyst` missed a technical edge case that changes business behavior (e.g., concurrency conflict UX, rollback behavior, capacity limits, session expiry, data retention), ask the human concise clarifying questions BEFORE writing `design.md`.

## Step 3: Apply the Anti-Over-Engineering & Didactic Standard

1. **Right-size to real scale:** TagsFlow AI targets small technical teams (≤20 memberships/workspace, ~50–100 concurrent users initially, 1 region, 1 backend instance, low operating cost). Reject microservices, Kafka, RabbitMQ, Kubernetes, or Redis without measured evidence.
2. **Teach clearly:** Keep writing concise and direct. Whenever introducing a non-obvious technical term (e.g., *idempotencia*, *optimistic locking*, *BFF*, *IDOR*, *Ports & Adapters*), include a brief 1-line plain-language explanation right next to it.
3. **Every material decision MUST explain:**
   - **What is recommended** for the current scale.
   - **Why** this option fits best (concrete trade-offs).
   - **What alternatives were rejected** and why.
   - **Evolution trigger:** the exact measurable signal (load, latency, team size) that would justify adding complexity later without rewriting the domain.

## Step 4: Impact Analysis & Modular Execution Slices (`design.md` + `tasks.md`)

1. Document impact across:
   - Module/layer boundaries (Ports & Adapters or Spring Modulith hexagonal seams).
   - Contracts (`/api/v1`, OpenAPI 3.1, DTO separation, RFC 9457 Problem Details).
   - Data, transactions, optimistic locking (`expectedVersion`), idempotency, security/redaction, and rollback.
   - Approved dependency matrix (never silently change versions).
2. Decompose `tasks.md` into **modular implementation slices**:
   - A full ticket may naturally cover 10–20 files; group work into cohesive slices of roughly **1–3 files per dispatched `Implementation` subagent** (4–5 acceptable when tightly coupled).
   - Specify **exact target file paths** and **what must be added or changed** per file. Include line ranges (`file#Lstart-Lend`) when readily known and helpful, without burning tokens hunting exact line numbers everywhere.

## Step 5: Technical Escalation Mode (After 2 Failed Implementation Attempts)

When invoked by `Orchestrator` for rescue:
1. Inspect only the failing diff, trimmed error log, and affected interfaces.
2. Identify root cause (design flaw vs wrong approach vs spec/dependency conflict).
3. Return either a **surgical fix plan** (exact files + corrected approach) OR recommend **human escalation** if a spec or dependency-fallback decision is required.

## Validation

Run `openspec validate --change "<change-name>" --strict` (or `openspec validate --all --strict`) before handing off for human approval.
