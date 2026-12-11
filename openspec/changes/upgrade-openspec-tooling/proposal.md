## Why

The monorepo needs one reproducible OpenSpec workflow for Codex and Antigravity. OpenSpec 2.3.0 supports shared project skills and improves validation and archiving.

## What Changes

- Pin OpenSpec 2.3.0 in CI and document the same CLI version for local work.
- Keep shared project skills for Codex and Antigravity and retire the OpenCode integration.
- Preserve the existing product definitions, task progress, and application code.

## Capabilities

### New Capabilities

- `repository-openspec-tooling`: Shared agent skills and reproducible specification validation.

### Modified Capabilities

None.

## Impact

The root OpenSpec workspace continues to serve both components. The upgrade affects the development tooling, documentation, and specification validation workflow.
