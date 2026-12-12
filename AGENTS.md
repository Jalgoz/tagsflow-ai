# AGENTS.md

`Jalgoz/tagsflow-ai` is the primary monorepo. On `main`, the frontend currently runs with browser-local storage and a user-provided Groq key while transitioning toward the Cloud MVP; the backend foundation is specified in OpenSpec and awaits implementation in `backend/`.

## Agentic Engineering Harness (On-Demand Activation)

This repository includes an 11-agent harness shared by **Antigravity** and **Codex** (`.harness/agents/*.md`, `.codex/agents/*.toml`, `.agents/skills/`). Do **not** force the full Orchestrator pipeline on casual questions, but automatically recognize and load the exact role whenever invoked by name (no need for the user to paste file paths or directives):
- **Calling `Orchestrator` / `orquestador`:** Automatically follow `.harness/agents/orchestrator.md` and `.agents/skills/dev-workflow/SKILL.md` (5-line Routing Card, Context Firewall, skip `Business Analyst`/`Architect` on already-approved OpenSpec changes such as `establish-backend-foundation`, delegate to real isolated subagents, enforce independent reviews + `node scripts/harness/check-gates.mjs`, zero self-approval).
- **Calling any specialist directly** (e.g., `Codebase Investigator` / `investigador`, `Business Analyst`, `Architect` / `arquitecto`, `QA Planner`, `Implementation`, `Code Reviewer`, `QA Tester`, `Security Reviewer`, `Process Evaluator`, `Learning Agent`): Automatically load its canonical contract from `.harness/agents/<agent>.md` (and spawn `.codex/agents/<agent>.toml` in Codex when delegating) and respect its read-only/write boundaries and `.harness/context-map.md`.
- **Unaddressed code/DB questions:** Answer cleanly in read-only mode (delegating to `Codebase Investigator` when broad codebase/flow tracing is helpful) without triggering planning or implementation pipelines.

## Component instructions & contract ownership

- Follow [frontend/AGENTS.md](frontend/AGENTS.md) for frontend development and [backend/AGENTS.md](backend/AGENTS.md) for backend development.
- Follow [.harness/engineering-standards.md](.harness/engineering-standards.md) for universal engineering craft, [.harness/context-map.md](.harness/context-map.md) for progressive context loading, and [docs/ai-workflow.md](docs/ai-workflow.md) for orchestrated multi-agent workflows.
- Use the root OpenSpec workspace (`openspec/`). Read the relevant canonical specs and active changes before editing. Propose and review one focused OpenSpec change before implementing significant work.
- Ownership hierarchy: the root Cloud MVP specification owns product behavior; `backend/` owns technical architecture, the canonical OpenAPI contract, data, and security; `frontend/` consumes the API snapshot and owns UI behavior.

## Git workflow & branches

- Keep `main` stable and runnable. Never commit incomplete or broken work directly to `main`.
- Use one focused branch per cohesive change with standard prefixes: `feat/<short-name>`, `fix/<short-name>`, `refactor/<short-name>`, `docs/<short-name>`, or `chore/<short-name>` (matching the OpenSpec change when applicable, unless the user requests a specific name).
- Use Conventional Commits (`<type>(<optional-scope>): <short description>`). Keep commits small, focused, and free of unrelated or generated files. Review the diff before committing.
- `standalone` retains the root frontend layout and publishes the local-first application to GitHub Pages. Keep backend dependencies off that branch.

## Verification commands

- Frontend (from `frontend/`): `npm run lint`, `npm run test`, `npm run build`
- OpenSpec (from repository root): `openspec validate --all --strict`
- Backend (from `backend/`, once `pom.xml` exists): `bash ./mvnw --batch-mode verify`

## Security & local data

- Keep credentials, API keys, local data, backups, database dumps, and `.env` files out of source control. Use non-secret placeholders in committed examples (e.g., `.env.example`).
