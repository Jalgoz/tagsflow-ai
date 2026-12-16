# repository-openspec-tooling Specification

## Purpose
Define shared project-scoped OpenSpec workflow skill discovery for Codex and Antigravity and pinned OpenSpec CLI validation consistency across local environments and CI.

## Requirements

### Requirement: Shared OpenSpec skills
The monorepo SHALL keep project-scoped OpenSpec skills for Codex and Antigravity in a shared root location.

#### Scenario: A supported agent opens the monorepo
- **WHEN** Codex or Antigravity loads the workspace
- **THEN** the agent can discover the project's OpenSpec workflow skills

### Requirement: Consistent OpenSpec validation
The documented local CLI version and the CI validation command SHALL use the same pinned OpenSpec release.

#### Scenario: CI validates specifications
- **WHEN** the backend CI validates the root workspace
- **THEN** the pinned CLI runs strict validation against the existing specifications and active changes
