---
name: tdd-implementation
description: >-
  Execute modular implementation slices using strict Red-Green-Refactor TDD, stack-specific
  guardrails (frontend React/TS or backend Java/Spring), and pre-implementation learnings checks.
  Use when implementing code or test slices assigned by the Orchestrator.
---

# TDD Implementation

Implement one cohesive, bounded slice with verifiable TDD evidence while obeying architectural boundaries and recorded learnings.

## Step 1: Load Only Matching Stack Context & Learnings

1. Read the assigned slice paths (and line ranges when provided), relevant `design.md` section, and `QA Planner` test matrix.
2. Load `.harness/engineering-standards.md` (universal craft: SOLID/DIP, reuse before reinventing, zero hardcoded literals, immutability, zero duplicate libraries) and **only** the matching component stack:
   - **Frontend (`frontend/`):** read `frontend/AGENTS.md`, [references/frontend-react.md](./references/frontend-react.md), `.harness/learnings/frontend.md`, and `.harness/learnings/testing.md`.
   - **Backend (`backend/`):** read `backend/AGENTS.md`, [references/backend-spring.md](./references/backend-spring.md), `.harness/learnings/backend.md`, and `.harness/learnings/testing.md`.
3. Never load the opposite stack reference or unrelated files.

## Step 2: Red — Write Failing Test First

When TDD applies (business logic, use cases, adapters, UI flows, API contracts, security/redaction probes):
1. Start with the exact first failing test listed in `QA Planner`'s **TDD Starting Order**.
2. Run the targeted test command (via `node scripts/harness/run-trimmed.mjs` when available) and confirm it fails for the **expected reason** (missing behavior or assertion failure — not a syntax typo).

## Step 3: Green — Minimal Clean Implementation

1. Write the smallest clean implementation that makes the failing test pass while respecting all layer boundaries in the loaded stack reference.
2. Repeat Red → Green for each remaining test case in the slice's QA matrix (happy path, negative/boundary, edge cases).
3. Never modify files outside your assigned slice without escalating to `Orchestrator`.

## Step 4: Refactor & Local Verification

1. Refactor for clarity, small modular functions/components, explicit types, and zero duplication while keeping all tests green.
2. Run targeted component checks:
   - **Frontend (`frontend/`):** targeted Vitest suite + `npm run lint` + `npm run build` (when slice completes).
   - **Backend (`backend/`):** targeted Maven/JUnit/Modulith/Testcontainers test command once `pom.xml` exists.
3. If you encounter a genuine spec contradiction or compatibility-gate failure (e.g., Spring Boot `4.1.x` failure), **STOP immediately** and report it to `Orchestrator` — never improvise silent fallbacks.

## Step 5: Evidence-Backed Handoff (No Self-Approval)

Return a concise handoff to `Orchestrator` containing:
- Exact files modified/created.
- TDD Red → Green evidence (commands + exit codes).
- Any `LRN-*` learnings respected.
- Remaining risks or blockers (if any).
- Never declare the overall ticket "approved" or "finished" — independent `Code Reviewer` and `QA Tester` must verify first.
