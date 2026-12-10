# AGENTS.md

`Jalgoz/tagsflow-ai` is the primary repository. The frontend currently runs with browser-local storage and a user-provided Groq key. The backend foundation is specified in OpenSpec and awaits implementation.

- Follow [frontend/AGENTS.md](frontend/AGENTS.md) for frontend development and [backend/AGENTS.md](backend/AGENTS.md) for backend development.
- Use the root OpenSpec workspace. Read the relevant canonical specs and active changes before editing. Propose and review one focused OpenSpec change before implementing significant work.
- The root Cloud MVP specification owns product behavior. The backend component owns technical architecture, the canonical API, data and security. The frontend consumes the API snapshot and owns UI behavior.
- Keep `main` stable. Use focused branches and Conventional Commits. Review the diff and run applicable checks before committing.
- `standalone` retains the root frontend layout and publishes the local-first application to GitHub Pages. Keep backend dependencies off that branch.
- Run frontend checks from `frontend/` and OpenSpec validation from the root. Run backend checks from `backend/` when its Maven build is available.
- Keep credentials, local data, and environment files out of source control. Use non-secret placeholders in committed examples.
