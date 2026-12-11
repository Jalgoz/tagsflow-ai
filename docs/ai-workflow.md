# Agentic Engineering Harness (`docs/ai-workflow.md`)

TagsFlow AI uses a reusable, tool-agnostic **Agentic Engineering Harness** built on **Spec-Driven Development (OpenSpec)**, **TDD**, **Context Engineering**, **deterministic quality gates**, and **human-in-the-loop continuous learning**. It works seamlessly across **Antigravity** and **Codex CLI**.

> This harness belongs strictly to the engineering workflow — it does not add runtime dependencies to the TagsFlow AI product.

---

## 1. End-to-End Conditional Workflow

```mermaid
flowchart TD
    Req["Task Request"] --> Orc["Orchestrator (5-line Routing Card)"]
    Orc -->|"Codebase / DB / Flow Q&A (read-only)"| Inv["Codebase Investigator (read-only Q&A)"]
    Orc -->|"New feature / arch change (no spec)"| Plan["Business Analyst -> Architect -> Human Approval"]
    Orc -->|"Approved OpenSpec change (e.g. establish-backend-foundation)"| Fast["Skip BA & Architect -> Spec Validation"]
    Orc -->|"Bugfix"| Bug["QA Planner (repro test)"]

    Plan --> QAP["QA Planner (Test Matrix & TDD Order)"]
    Fast --> QAP
    QAP --> Impl["Implementation (1..N Modular Slices, TDD)"]
    Bug --> Impl

    Impl --> Rev{"Independent Verification (Parallel)"}
    Rev --> CR["Code Reviewer (read-only)"]
    Rev --> QAT["QA Tester (check-gates + trimmed logs)"]
    Rev -->|"Auth / Secrets / API / Data"| SEC["Security Reviewer (read-only)"]

    CR --> Gate{"All Passed?"}
    QAT --> Gate
    SEC --> Gate

    Gate -->|"Fail #1"| Impl
    Gate -->|"Fail #2 (technical)"| Rescue["Architect Rescue (1x) -> Implementation"]
    Gate -->|"Fail #2 (business/fallback) or Fail #3"| HumanStop["STOP: Escalate to Human"]
    Rescue --> Rev

    Gate -->|"Passed"| Crit{"Critical / Merge?"}
    Crit -->|"Yes"| HumanApp["Human Approval Gate"]
    Crit -->|"No"| Close["Process Evaluator -> Learning Agent -> Finish Task"]
    HumanApp --> Close
```

---

## 2. Single Source of Truth Architecture

| Directory / File | Responsibility | Shared By |
| --- | --- | --- |
| `AGENTS.md`, `frontend/AGENTS.md`, `backend/AGENTS.md` | Lean always-on permanent rules (hierarchical by directory) | Antigravity + Codex |
| `openspec/` | Product specifications (`specs/`), active changes (`changes/`), and history (`archive/`) | Antigravity + Codex + CI |
| `.agents/skills/` | 12 custom harness skills (with progressive `references/` per stack) + official OpenSpec skills | Antigravity + Codex |
| `.harness/agents/` | Canonical senior contracts for all 11 agents (roles, permissions, model tiers) | Antigravity + Codex |
| `.harness/engineering-standards.md` | Portable, language-agnostic craft & architecture standards (SOLID/DIP, DRY/reuse, immutability, zero hardcoded literals, zero duplicate libraries) | Architect, Implementation, Code Reviewer |
| `.harness/knowledge/` | Modular living project knowledge base split for progressive loading: `architecture/{overview,frontend,backend}.md` & `business/{overview,frontend-product,cloud-domain}.md` | Architect, Business Analyst, Investigator, Reviewers |
| `.harness/context-map.md` | 7-tier progressive context loading matrix + strict **Context Firewall** | All agents |
| `.harness/learnings/` | Versioned, deduplicated learnings by domain (`frontend`, `backend`, `security`, `testing`, `orchestration`) + human-approved `proposals/` | Implementation, Reviewers, Learning Agent |
| `.harness/evals/` | `process-rubric.md` (0–100 process audit) + `agent-evals/` (reproducible behavioral benchmarks) | Process Evaluator + Maintainers |
| `scripts/harness/` | Deterministic zero-dependency Node.js gates (`check-gates.mjs`, `check-secrets.mjs`, `validate-harness.mjs`, `run-trimmed.mjs`, `hook-guard.mjs`) | Local CLI + Hooks + CI |
| `.agents/hooks.json` | Antigravity `PreToolUse` safety guardrail (`deny` direct commits/push to `main`/`standalone` and `.env` access) | Antigravity |
| `.codex/config.toml` & `.codex/agents/*.toml` | Codex CLI defaults and 10 real custom subagent adapters with model + reasoning effort + sandbox enforcement | Codex |

---

## 3. Agents & Token-Conscious Model Strategy

- **Context Firewall:** Only `Orchestrator` sees the full conversation. Every subagent runs in an isolated context window with a closed **Context Packet** (never dumping opposite-stack references or 2,000-line raw logs).
- **Multi-Slice Dispatch:** Full tickets may span 10–20 files; `Orchestrator` dispatches modular `Implementation` subagent slices (~1–3 files each; 4–5 when tightly coupled).
- **Zero Self-Approval:** `Code Reviewer`, `QA Tester`, `Security Reviewer`, and `Process Evaluator` run independently from `Implementation`.

| Agent | Antigravity `Model` | Codex `model` | Codex `reasoning_effort` | Permissions |
| --- | --- | --- | --- | --- |
| `Orchestrator` | `inherit` *(UI choice)* | `gpt-6.1-terra` | `high` | Coordinator |
| `Codebase Investigator` | `flash` | `gpt-6.1-terra` | `medium` | `read-only` (code, OpenSpec, local DB `SELECT` only) |
| `Business Analyst` | `flash` | `gpt-6.1-terra` | `medium` | OpenSpec `proposal`/`specs` only |
| `Architect` | `inherit` | `gpt-6.2-sol` | `xhigh` | OpenSpec `design`/`tasks` only |
| `QA Planner` | `inherit` | `gpt-6.1-terra` | `high` | `read-only` |
| `Implementation` | `inherit` | `gpt-6.2-sol` | `medium` | Scoped to assigned component |
| `Code Reviewer` | `inherit` | `gpt-6.2-sol` | `high` | `read-only` |
| `QA Tester` | `flash` | `gpt-6-luna` | `xhigh` | Test/gate runner + `.harness/runs/` logs |
| `Security Reviewer` | `inherit` | `gpt-6.2-sol` | `high` | `read-only` |
| `Process Evaluator` | `flash` | `gpt-6.1-terra` | `low` | `read-only` (metadata only) |
| `Learning Agent` | `flash` | `gpt-6.1-terra` | `low` | `.harness/learnings/` only |

---

## 4. Day-to-Day Commands

```bash
# Run path-aware deterministic gates (secrets, OpenSpec, harness, frontend/backend checks)
node scripts/harness/check-gates.mjs

# Run all gates across the repository
node scripts/harness/check-gates.mjs --all

# Validate harness contracts, Codex TOMLs, skills, schemas, learnings, and hooks
node scripts/harness/validate-harness.mjs

# Scan for committed secrets or forbidden files (.env, keys, dumps)
node scripts/harness/check-secrets.mjs

# Run any verbose test/build command with trimmed output (full log saved in .harness/runs/)
node scripts/harness/run-trimmed.mjs --cwd frontend --name fe-test -- npm run test
```

## 5. Three Distinct Verification Layers

1. **Product Tests** (`frontend/` Vitest + RTL, upcoming `backend/` JUnit 6 + PostgreSQL Testcontainers + Spring Modulith): verify TagsFlow AI features work.
2. **Process Evaluation** (`.harness/evals/process-rubric.md`): scores how a real task run followed routing, context discipline, TDD, independent validation, and honest observability (never fabricating unavailable token metrics).
3. **Agent & Skill Evals** (`.harness/evals/agent-evals/`): reproducible golden fixtures run whenever agent contracts or skills change.
