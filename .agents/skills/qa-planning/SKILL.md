---
name: qa-planning
description: >-
  Create a risk-based QA test plan, test pyramid mapping, negative/boundary cases, and TDD starting
  order before implementation begins. Use whenever a code, persistence, API, or configuration task is
  ready for implementation.
---

# Risk-Based QA Test Planning

Produce a concise, executable test plan **before** `Implementation` writes production code.

## Step 1: Load Minimal QA Planning Context

Read:
1. Affected component permanent rules (`frontend/AGENTS.md` OR `backend/AGENTS.md`).
2. Active `specs/`, `design.md`, and the target slice in `tasks.md`.
3. `.harness/learnings/testing.md` (to catch known past failure modes upfront).

## Step 2: Map Scenarios to the Right Test Pyramid Layer

Assign each OpenSpec `WHEN / THEN` requirement and edge case to the cheapest high-signal layer:

### Frontend (`frontend/`)
- **Unit (Vitest):** pure domain rules, derived calculations (e.g., progress), Zod schemas.
- **Adapter (Vitest):** repository/AI provider behavior and error mapping in isolation.
- **Component / Flow (Vitest + React Testing Library):** user-visible behavior, required field `*`, mutually exclusive create/edit/delete states, `ConfirmDialog` warnings, toast notifications, Global Kanban status-only boundaries.

### Backend (`backend/`)
- **Unit (JUnit 6 + AssertJ + Mockito):** pure domain invariants and use cases (no Spring context).
- **Module Boundary (Spring Modulith):** verify declared boundaries AND include negative tests proving forbidden cross-module access fails.
- **Integration (PostgreSQL Testcontainers — NEVER H2):** Flyway migrations, repository queries, workspace scoping (IDOR negative tests), `expectedVersion` optimistic locking (`409 RESOURCE_VERSION_CONFLICT`), transactional rollback.
- **External HTTP (WireMock):** Groq / Keycloak integration behavior and failure paths.
- **Diagnostics / Security Probes:** assert missing secrets fail safely and secrets/tokens/raw prompts never leak into logs, errors, or Actuator.

## Step 3: Enforce Mandatory Coverage Categories

Every QA Plan MUST include:
1. **Happy path cases** traced 1-to-1 to OpenSpec scenarios.
2. **Negative & boundary cases** (empty/invalid inputs, capacity limits, stale versions, cross-workspace unauthorized access, missing config).
3. **Regression scope** (which existing tests/flows could break and must stay green).
4. **TDD Starting Order** (exact first failing test `Implementation` should write).
5. **Exact verification commands** for `Implementation` and `QA Tester`.

## Output Format

Deliver a compact markdown QA Test Plan with:
- Target scope (`change`, `taskId`, `component`)
- Test Matrix table (`Case ID | Scenario / Risk | Layer | Precondition & Input | Expected Assertion`)
- TDD Starting Order
- Regression & Gate Commands
- Applicable `LRN-QA-*` learnings (if any)
