# TagsFlow AI — Context Map (Single Source of Truth)

This document defines the **progressive context loading** rules for all agents working in `Jalgoz/tagsflow-ai`.
Agents MUST load only the minimum tiers required for their role and task. Never load all canonical specs or both stacks indiscriminately.

---

## Context Tiers & Single Source of Truth

| Tier | Category | Canonical Sources | Loading Policy |
| --- | --- | --- | --- |
| **T1** | **Permanent Rules** | `AGENTS.md`, `frontend/AGENTS.md`, `backend/AGENTS.md` | Always-on hierarchically by directory. Keep concise (<20K aggregate token budget). |
| **T2** | **Product & Business Knowledge** | `.harness/knowledge/business/{overview,frontend-product,cloud-domain}.md`, `openspec/specs/<capability>/spec.md`, `openspec/changes/define-tagsflow-ai-cloud-mvp/` | Progressive: read `business/overview.md` + **only** `frontend-product.md` OR `cloud-domain.md` (both only for cross-cutting/migration work), then only affected canonical specs. |
| **T3** | **Architecture Knowledge & Standards** | `.harness/knowledge/architecture/{overview,frontend,backend}.md`, `.harness/engineering-standards.md`, `docs/monorepo.md`, `openspec/config.yaml`, relevant `openspec/changes/*/design.md` | Progressive: read `architecture/overview.md` + **only** `frontend.md` OR `backend.md` (both only for `shared-contract`), plus `.harness/engineering-standards.md` for universal craft. |
| **T4** | **Active Specification** | `openspec/changes/<active-change>/{proposal,design,specs,tasks}.md` | Load **only** for the active OpenSpec change (`openspec list --json` / `openspec status --change <name> --json`). Version-agnostic across OpenSpec CLI 1.3.x and 2.3+. |
| **T5** | **Stack Playbooks & Skills** | `.agents/skills/<skill>/SKILL.md` + `references/{frontend-react,backend-spring}.md` | Progressive Disclosure: read `SKILL.md` only when activated, and load **only** the stack reference matching the touched component (`frontend/` OR `backend/`). |
| **T6** | **Curated Learnings** | `.harness/learnings/{frontend,backend,security,testing,orchestration}.md` | Selective: load **only** the learning file(s) matching the active domain before implementing or reviewing. |
| **T7** | **Operational Context** | `git status`, `git diff`, `.harness/runs/<run-id>/state.json`, gate/test outputs | Ephemeral runtime state generated during task execution. Never commit `.harness/runs/`. |

---

## Role-to-Tier Loading Matrix

| Agent | Required Tiers | Conditional / Optional | Explicitly Forbidden to Bulk-Load |
| --- | --- | --- | --- |
| **Orchestrator** | T1 (root), T4 (status/tasks), T7 (`git status`, run state) | T6 (`orchestration.md`), T3 (`docs/monorepo.md`) | Full source trees or all 21 `openspec/specs/` |
| **Codebase Investigator** | `.harness/knowledge/README.md` (then only matching slice) + targeted source/migration/OpenSpec files | T2/T4 affected specs, local dev DB read-only `SELECT` | Editing files, `.env` secrets, unrelated stack files |
| **Business Analyst** | T1 (root), `.harness/knowledge/business/overview.md` + matching `frontend-product.md` OR `cloud-domain.md`, affected T2 specs, T4 (if draft exists) | T6 (`orchestration.md`) | Implementation source files unless verifying current behavior |
| **Architect** | T1 (root + affected component), T3, T4 (`proposal.md`, `specs/`) | T2 (affected capabilities), T6 (affected stack) | Unrelated frontend/backend UI or test boilerplate |
| **QA Planner** | T1 (affected component), T4 (`specs/`, `design.md`, `tasks.md`), T6 (`testing.md`) | T2 (affected capabilities) | Unrelated modules |
| **Implementation** | T1 (affected component), T3 (`.harness/engineering-standards.md`), T4 (assigned task + spec/design), T5 (`tdd-implementation` + matching stack ref), T6 (matching stack + `testing.md`), T7 (QA plan) | Affected source/test files only | Opposite stack references (`backend-spring.md` on FE tasks and vice versa) |
| **Code Reviewer** | T1 (affected component), T3 (`.harness/engineering-standards.md`), T4 (`specs/`, `design.md`), T5 (`code-and-arch-review` + matching checklist), T6 (matching stack), T7 (`git diff`) | Immediate caller/callee files, `package.json` / `pom.xml` | Full codebase scan |
| **QA Tester** | T4 (task acceptance criteria), T5 (`qa-verification`), T6 (`testing.md`), T7 (QA plan + `git diff` + command output) | Affected test files | Unrelated specs or design docs |
| **Security Reviewer** | T1 (root + affected component), T2 (`cloud-mvp-contract`, `cloud-ai-byok`), T5 (`security-review`), T6 (`security.md`), T7 (`git diff`) | Auth/config/persistence/adapter files touched | Styling or pure UI copy files |
| **Process Evaluator** | T5 (`workflow-evaluation`), `.harness/evals/process-rubric.md`, T7 (`state.json`, `metrics.json`, agent verdicts) | T4 (`tasks.md`) | Application source code |
| **Learning Agent** | T5 (`capture-learnings`), T6 (target domain file for deduplication), T7 (review/QA/security/process reports) | Existing proposals in `.harness/learnings/proposals/` | Application source code |

---

## Context Firewall & Inter-Agent Communication Boundaries

To maximize quality, prevent confirmation bias, and protect token budgets:

1. **Orchestrator-only global chat visibility:** Only `Orchestrator` sees the full conversation history. Every delegated subagent starts in a fresh context window with a minimal **Context Packet** containing only its exact target paths, line ranges, and contract.
2. **Planning pair (`Business Analyst` ↔ `Architect`):** May exchange clarifications during planning via OpenSpec artifacts (`proposal.md`, `specs/`, `design.md`) and `Orchestrator`.
3. **Isolated `Implementation`:** Does **not** read the full chat or BA/Architect debates. Receives only the modular task slice (with exact file paths and line ranges), relevant `design.md` section, QA plan, component `AGENTS.md`, matching stack reference, and domain learnings.
4. **Isolated Independent Reviewers (`Code Reviewer`, `QA Tester`, `Security Reviewer`):** Do **not** read `Implementation`'s internal reasoning or planning chat. Receive only `git diff`, acceptance criteria, and their independent checklists/learnings.
5. **Trimmed command logs by default:** `QA Tester` and `Implementation` should run verbose test/build commands through the trimmed-log runner (`scripts/harness/run-trimmed.mjs`) so agents receive only the summary + 20–30 error lines, keeping full logs on disk under `.harness/runs/<run-id>/logs/` for on-demand inspection.

---

## Anti-Drift & Maintenance Rules

1. **Never duplicate canonical specs** into `.harness/` or `.agents/skills/`. Always point to `openspec/specs/` or `openspec/changes/`.
2. **Keep `AGENTS.md` lean** (permanent invariants and commands only). Move step-by-step procedures to `.agents/skills/` and stack deep-dives to `references/`.
3. **OpenSpec version resilience**: Always inspect active changes dynamically via the `openspec` CLI (`list`, `status`, `validate --all --strict`) rather than assuming internal CLI metadata formats tied to a single minor version.
4. **Update this map** whenever a new canonical knowledge directory or component is introduced.
