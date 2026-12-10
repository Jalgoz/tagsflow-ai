## Why

TagsFlow needs a single repository for upcoming Cloud work while keeping its working local-first frontend available as a standalone demo.

## What Changes

- Preserve the standalone frontend on `standalone` and deploy it to GitHub Pages.
- Move frontend files to `frontend/` and import the backend foundation history under `backend/`.
- Keep one root OpenSpec workspace and retain existing agent workflows and component instructions.
- Add independent CI and update development documentation for the new layout.

## Capabilities

### New Capabilities

- `repository-monorepo` covers repository layout, history preservation, standalone publishing, and validation.

### Modified Capabilities

None.

## Impact

Run frontend commands from `frontend/` on `main` and from the repository root on `standalone`. Backend Phase 2 stays pending. Existing frontend product behavior and Cloud architecture decisions carry over.
