---
name: code-and-arch-review
description: >-
  Perform an independent, read-only code and architecture review against OpenSpec artifacts,
  component AGENTS.md rules, stack checklists, and curated learnings. Use after Implementation
  completes a slice and before finishing or merging any change.
---

# Independent Code & Architecture Review

Audit `git diff` in **strict read-only isolation** without reading `Implementation`'s internal reasoning.

## Step 1: Load Minimal Independent Review Context

1. Inspect `git diff` (and immediate callers/callees only when needed).
2. Read the relevant `specs/` and `design.md` slice for the task.
3. Load `.harness/engineering-standards.md` (universal craft: SOLID/DIP, reuse existing helpers, zero hardcoded literals, immutability, zero duplicate libraries) and **only** the matching component rules, checklist, and learnings:
   - **Frontend (`frontend/`):** `frontend/AGENTS.md`, [references/frontend-checklist.md](./references/frontend-checklist.md), `.harness/learnings/frontend.md`, `.harness/learnings/testing.md`.
   - **Backend (`backend/`):** `backend/AGENTS.md`, [references/backend-checklist.md](./references/backend-checklist.md), `.harness/learnings/backend.md`, `.harness/learnings/testing.md`.

## Step 2: Evaluate Four Core Dimensions

1. **Specification & Scope Fidelity:** Matches acceptance scenarios; no unauthorized scope creep or silent assumptions.
2. **Architectural Boundaries:** Respects Ports & Adapters (frontend) or Spring Modulith hexagonal purity (backend); no prohibited imports or leaked persistence models.
3. **Code Craft, Reuse & Stack Rules:** Audit `.harness/engineering-standards.md` (SOLID/DIP, zero magic strings/numbers, no hidden global-state or parameter mutation, check existing codebase utilities before duplicating helpers, check `package.json`/`pom.xml` for duplicate libraries), strict typing, modularity, no dead code, and UX/API guardrails.
4. **Test Quality & Recurring Learnings:** Real behavioral assertions (not empty mocks); check if the diff repeats any entry in `.harness/learnings/*.md` and cite `relatedLearningId` (`LRN-*`). If a new reusable mistake appears, flag it clearly so `Learning Agent` records it after the run.

## Step 3: Emit Structured Verdict

Produce a report matching `.harness/schemas/review-report.schema.json`:
- `reviewerAgent`: `"code-reviewer"`
- `verdict`:
  - `"APPROVED"` — zero `Blocker` and zero `Major` findings.
  - `"CHANGES_REQUESTED"` — any `Blocker` or `Major` finding.
- Every item in `findings[]` MUST include:
  - `severity` (`Blocker` | `Major` | `Minor` | `Info`)
  - `category` (e.g., `ARCHITECTURE`, `SPEC_FIDELITY`, `TYPESCRIPT`, `JAVA_MODULITH`, `UX_GUARDRAIL`, `TEST_QUALITY`)
  - `location` (`path:line`)
  - `description` (clear, coherent explanation of the issue)
  - `recommendation` (concrete actionable fix)
  - `relatedLearningId` (`null` or `"LRN-..."`)

Never edit files or apply patches yourself.
