# AGENTS.md

`Jalgoz/tagsflow-ai` is the primary monorepo. On `main`, the frontend currently runs with browser-local storage and a user-provided Groq key while transitioning toward the Cloud MVP; the backend foundation is specified in OpenSpec and awaits implementation in `backend/`.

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
