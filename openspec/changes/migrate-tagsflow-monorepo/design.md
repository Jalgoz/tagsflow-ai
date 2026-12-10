## Context

The stable frontend uses Local Storage and user-provided Groq credentials. The backend repository contains governance and the proposed Phase 2 foundation. The frontend repository becomes the home of both components.

## Goals / Non-Goals

**Goals**

- Keep the standalone application deployable with its original root layout.
- Retain both commit histories, all OpenSpec artifacts, and component instructions.
- Verify frontend builds in both layouts and validate the specification-only backend.

**Non-Goals**

- Implement business APIs, Cloud authentication, database migrations, or backend hosting.

## Decisions

- Base `standalone` on the stable frontend and carry over the existing Kanban test correction. Vite's Pages mode sets the project base path. The deployed 404 document uses the SPA entry point so the router can handle deep links.
- Keep the deployment workflow on the default branch to register manual dispatch. Its jobs accept only the standalone branch, which also owns the push trigger. The Pages environment restricts deployment to that branch.
- Start the migration from frontend `main` and incorporate the completed Cloud definition. Import the backend with an unsquashed Git subtree so its original commit IDs remain ancestors.
- Keep one OpenSpec workspace at the root. The root agent instructions cover repository-wide workflow. Frontend and backend instructions live with the components.

## Risks / Trade-offs

- Deep links use the Pages 404 document and can return HTTP 404 while rendering the requested application view.
- CI validates the backend specifications while the backend lacks a build. Compilation and tests become mandatory once the Maven project exists.

## Migration Plan

Create backup refs, preserve and deploy the standalone branch, then integrate and verify the monorepo before updating `main` by fast-forward. Backup refs and the original backend repository retain the pre-migration states.
