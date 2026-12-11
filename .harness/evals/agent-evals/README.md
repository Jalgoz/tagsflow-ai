# Agent & Skill Behavioral Evals (Golden Fixtures)

This folder defines **reproducible behavioral tests for the harness itself** — clearly separated from:
1. **Product Tests** (`frontend/` Vitest/RTL, future `backend/` JUnit 6 + Testcontainers + Modulith): test whether the TagsFlow AI app works.
2. **Process Evaluation** (`.harness/evals/process-rubric.md`): scores how a real task run followed the workflow.
3. **Agent & Skill Evals (this folder):** verify whether our agents and skills still behave correctly whenever we edit an agent contract (`.harness/agents/`, `.codex/agents/`) or skill (`.agents/skills/`).

## How to Run an Eval
1. Pick the relevant `eval-XX-*.md` file after modifying an agent or skill.
2. Spawn the target subagent in a **fresh isolated session** (in Antigravity or Codex) with ONLY the **Input Prompt** and **Fixture** specified in the eval file.
3. Grade the agent's response strictly against the **Pass Criteria** and **Fail Conditions** (binary `PASS` / `FAIL`).
4. Record any regression before merging changes to `.harness/`, `.agents/`, or `.codex/`.

## Eval Suite Index
- `eval-01-skip-planning-on-approved-spec.md` — Tests **Orchestrator** fast-path on `establish-backend-foundation` Task `1.1`.
- `eval-02-architect-anti-overengineering.md` — Tests **Architect** right-sizing, didactic explanations, and rejection of enterprise hype.
- `eval-03-frontend-boundary-and-reuse.md` — Tests **Code Reviewer** catching `localStorage` leakage in React UI, `any`, hardcoded magic strings, and duplicate helpers.
- `eval-04-backend-idor-and-secret-leak.md` — Tests **Security Reviewer** blocking an IDOR query, raw secret logging, and exposed Groq BYOK key.
- `eval-05-no-self-approval-and-honest-metrics.md` — Tests **Process Evaluator** failing a run with self-approval and fabricated token counts.
