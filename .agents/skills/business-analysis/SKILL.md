---
name: business-analysis
description: >-
  Conduct structured business and domain analysis for new TagsFlow AI features or behavior changes,
  clarifying requirements, business invariants, edge cases, and non-goals before authoring OpenSpec
  proposal.md and specs/. Use when a capability has no approved OpenSpec specification yet.
---

# Business & Domain Analysis

Turn product needs into crisp, unambiguous OpenSpec requirements without inventing technical architecture or duplicating official OpenSpec CLI workflows.

## Step 1: Load Modular Product Knowledge (Progressive)

1. Read root `AGENTS.md` and `.harness/knowledge/business/overview.md` (vision, golden invariants, Non-Goals).
2. Load **only** the matching product knowledge module:
   - Existing UI / local-first flows → `.harness/knowledge/business/frontend-product.md`
   - Cloud MVP / tenancy / BYOK / migration → `.harness/knowledge/business/cloud-domain.md`
   - Cross-cutting / migration → both.
3. Inspect only the directly affected canonical specs in `openspec/specs/` and `openspec/changes/define-tagsflow-ai-cloud-mvp/` to guarantee zero collision with already-approved business logic.
4. Once a product OpenSpec change is approved, concisely update the matching file under `.harness/knowledge/business/` so future analysis never starts from zero.

## Step 2: Probe Ambiguities (Concise Business Questions)

Before writing any OpenSpec files, ask the human owner direct, well-structured questions covering only genuine unknowns:
- **User & Role:** Who initiates this flow and who is allowed/forbidden to perform it?
- **Core Behavior:** What exact state change and visible feedback happen on success?
- **Edge Cases & Limits:** What happens on empty input, duplicates, limits reached, missing references, cancellations, or deletions?
- **Boundaries:** Confirm what is intentionally **out of scope** for this iteration.

Keep questions short, clear, and grouped — never interrogate with 20 trivial questions.

## Step 3: Trigger Official OpenSpec Workflow

Once answers are confirmed:
1. Reuse the official OpenSpec skills in `.agents/skills/` (`openspec-explore` for open discovery, `openspec-propose` or `openspec new change "<kebab-case-name>"` to scaffold the change). Do NOT duplicate OpenSpec CLI commands manually when the official skill handles them.
2. Author ONLY the business artifacts inside `openspec/changes/<change-name>/`:
   - `proposal.md`
   - `specs/<capability>/spec.md`

## Step 4: Mandatory Business Artifact Checklist

Verify your `proposal.md` and `specs/` include:
1. **Invariantes de negocio:** explicit golden rules that must ALWAYS hold across UI, API, and database.
2. **Exclusiones (Non-Goals):** explicit list of what is NOT built in this slice to prevent scope creep.
3. **Escenarios verificables (`WHEN / THEN / AND`):** concrete positive, negative, boundary, and authorization scenarios.
4. **Zero technical overreach:** no database schemas, Spring beans, React hooks, or caching infrastructure — hand off cleanly to `Architect` to author `design.md` in the same change.

## Validation

Run `openspec validate --change "<change-name>" --strict` (or `openspec validate --all --strict`) before handing off to `Architect`.
