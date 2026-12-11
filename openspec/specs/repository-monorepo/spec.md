# repository-monorepo Specification

## Purpose
Define repository layout, Git history preservation, standalone GitHub Pages publishing, and independent component CI for the TagsFlow AI monorepo.

## Requirements

### Requirement: History-preserving monorepo
The primary repository SHALL contain the frontend and backend in component directories and preserve both original Git histories. It SHALL provide one root OpenSpec configuration with all prior changes and archives and maintain component-specific agent instructions.

#### Scenario: Verify the migration
- **WHEN** the consolidated branch is checked
- **THEN** the original frontend and backend tips are reachable and all prior specifications are present
- **AND** the frontend passes its existing checks from its new directory

### Requirement: Standalone Pages deployment
The standalone branch SHALL keep the frontend independently usable with Local Storage and its existing Groq integration. GitHub Actions SHALL deploy Pages artifacts exclusively from standalone after lint, test, and build succeed.

#### Scenario: Open a standalone deep link
- **WHEN** a visitor opens or refreshes a frontend route under the Pages project path
- **THEN** the application loads its assets and React Router handles the original route

#### Scenario: Attempt to dispatch Pages from main
- **WHEN** a Pages workflow is manually dispatched from main
- **THEN** the workflow does not build or deploy a Pages artifact

### Requirement: Independent component validation
Main SHALL have path-aware frontend and backend CI. Backend CI SHALL validate OpenSpec and SHALL compile and test the backend when its Maven build is available.

#### Scenario: Backend remains specification-only
- **WHEN** backend CI runs before the Maven project exists
- **THEN** it validates OpenSpec successfully without attempting a Maven build
