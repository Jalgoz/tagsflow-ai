# AGENTS.md

`Jalgoz/tagsflow-ai` is the primary monorepo. On `main`, the frontend currently runs with browser-local storage and a user-provided Groq key while transitioning toward the Cloud MVP; the backend foundation is specified in OpenSpec and awaits implementation in `backend/`.

## Agentic Engineering Harness (Strict Opt-In — Never Forced)

This repository includes an optional 11-agent harness shared by **Antigravity** and **Codex** (`.harness/agents/*.md`, `.codex/agents/*.toml`, `.agents/skills/`). **Never trigger the Orchestrator pipeline, subagents, or heavy workflows automatically on normal messages or quick questions** (e.g., *"what Node version do we use?"*) — answer fast and directly in one turn with zero extra token overhead.

Activate the harness **only** when the user explicitly invokes it:
- **Calling an agent** via `@` file mention (autocompletes `.harness/agents/<agent>.md`, e.g., `@orchestrator`, `@architect`, `@codebase-investigator`, `@code-reviewer`), by explicit role name, or via Codex subagent (`.codex/agents/*.toml`): load that agent's contract and follow its exact boundaries, model tier, and `.harness/context-map.md`.
- **Calling `Orchestrator` (`@orchestrator`):** run `.harness/agents/orchestrator.md` + `.agents/skills/dev-workflow/SKILL.md` (5-line Routing Card, Context Firewall, skip `Business Analyst`/`Architect` on approved OpenSpec changes like `establish-backend-foundation`, real isolated subagents, independent reviews + `node scripts/harness/check-gates.mjs`, zero self-approval).
- **Calling a standalone skill** via `/` (Antigravity) or `$`/`/` (Codex) — autocompletes all skills in `.agents/skills/` (e.g., `/code-and-arch-review`, `/security-review`, `/architecture-design`): run **only** that skill without starting the full Orchestrator pipeline.

## Component instructions & contract ownership

- Follow [frontend/AGENTS.md](frontend/AGENTS.md) for frontend development and [backend/AGENTS.md](backend/AGENTS.md) for backend development.
- Follow [.harness/engineering-standards.md](.harness/engineering-standards.md) for universal engineering craft, [.harness/context-map.md](.harness/context-map.md) for progressive context loading, and [docs/ai-workflow.md](docs/ai-workflow.md) for orchestrated multi-agent workflows.
- Use the root OpenSpec workspace (`openspec/`). Read the relevant canonical specs and active changes before editing. Propose and review one focused OpenSpec change before implementing significant work.
- Ownership hierarchy: the root Cloud MVP specification owns product behavior; `backend/` owns technical architecture, the canonical OpenAPI contract, data, and security; `frontend/` consumes the API snapshot and owns UI behavior.

## Git workflow & branches

- Keep `main` stable and runnable. Never commit incomplete or broken work directly to `main`.
- Use one focused branch per cohesive change grouped by standard type prefix and OpenSpec/ticket ID when applicable: `<type>/TF-<NN>-<short-name>` (e.g., `feat/TF-04-keycloak-bff-auth`, `fix/TF-05-...`, `chore/TF-06-...`), or `<type>/<short-name>` for standalone maintenance without an OpenSpec phase/ticket number. Allowed prefixes: `feat/`, `fix/`, `refactor/`, `docs/`, `chore/`.
- **Branch type = commit type (never mix types in one branch):** Inside a `feat/` branch, all commits (including code-review adjustments) MUST remain `feat(...)` — reserve `fix/` branches and `fix(...)` commits strictly for bugs on code already merged into `main`. Keep unrelated harness or documentation maintenance in a separate `chore/` or `docs/` branch.
- Commit and PR title format: `TF-<NN> <type>(<optional-scope>): <short description>` when tied to an OpenSpec phase/ticket (e.g., `TF-04 feat(backend): implement Keycloak BFF session`), or `<type>(<optional-scope>): <short description>` otherwise. Keep commits small, focused, and free of unrelated or generated files.
- Prefer **Squash and Merge** into `main` so each PR lands as one clean commit per ticket.
- `standalone` retains the root frontend layout and publishes the local-first application to GitHub Pages. Keep backend dependencies off that branch.

## Verification commands

- Frontend (from `frontend/`): `npm run lint`, `npm run test`, `npm run build`
- OpenSpec (from repository root): `openspec validate --all --strict`
- Backend (from `backend/`, once `pom.xml` exists): `bash ./mvnw --batch-mode verify`

## Security & local data

- Keep credentials, API keys, local data, backups, database dumps, and `.env` files out of source control. Use non-secret placeholders in committed examples (e.g., `.env.example`).
