# Repository migration and Pages

`Jalgoz/tagsflow-ai` is the primary development repository. The original backend repository remains available as a historical reference.

## History and recovery

- `backup/pre-monorepo-frontend-main` points to the stable frontend at `0b0c92c`.
- `backup/pre-monorepo-cloud-contract` points to the completed Cloud definition at `9592750`.
- `backup/pre-monorepo-backend` in the original backend repository points to `8907836`.
- Git subtree imported the backend without squash. The original backend tip is an ancestor of the monorepo. The frontend source move retains the original blob contents.

## Standalone deployment

GitHub Pages uses GitHub Actions. The `github-pages` deployment environment permits the `standalone` branch. Pushing to that branch runs install, lint, tests, and the Vite Pages build before publishing `dist/`.

Run the workflow manually from GitHub Actions with `standalone` selected. GitHub discovers the workflow on the default branch. Both jobs check the branch before doing any work.

The site lives at `https://jalgoz.github.io/tagsflow-ai/`. Pages serves a copy of the app entry point for unmatched paths, so React Router can render a deep link or refresh. Pages can return HTTP 404 for that document while the app loads normally. Local Storage is scoped to the browser origin, so existing localhost data remains on localhost. Use the app's export and import flows if you want to transfer it.

## Cloud development

Use `frontend/` for the current local-first frontend and `backend/` for future Spring Boot implementation. Run OpenSpec at the repository root and start with `establish-backend-foundation`. Cloud hosting is a later phase.
