## Context

TagsFlow uses one OpenSpec workspace for its monorepo. The current CLI and generated integrations are pinned to 1.3.1. Codex and Antigravity are the supported agents.

## Goals / Non-Goals

- Upgrade the CLI used by the project and CI to 2.3.0.
- Generate the shared project skills for Codex and Antigravity with the official CLI.
- Keep application code, prior requirements, archive records, and implementation task progress intact.

## Decisions

Use the pinned npm CLI to preview and verify the upgrade on a dedicated branch. Keep project-scoped skills so a checkout carries the workflow. Remove the tracked OpenCode integration at the project owner's request. Add only the tools selected for this project.

Compare strict validation before and after the upgrade. If newer checks require changes, limit edits to specification formatting and make them reviewable. Pin the same version in GitHub Actions.

## Risks / Trade-offs

- The generator can replace installed skills. Review the planned paths and preserve custom instructions before upgrading.
- A tool can find skills only where its version supports workspace discovery. Verify the official project layout and the generated target list.

## Migration Plan

Keep the upgrade on its own branch for review. The existing checkout and baseline commit provide the rollback point.
