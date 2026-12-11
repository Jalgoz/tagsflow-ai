# TagsFlow AI — Modular Project Knowledge Base

This directory stores the **living domain and architectural knowledge** of `Jalgoz/tagsflow-ai`, split into focused modules so agents use **Progressive Disclosure** (load only the slice needed for the current task, never everything at once unless doing full-stack work).

---

## Knowledge Index (What to Load & When)

### Architecture Knowledge (`Architect`, `Codebase Investigator`, `Code Reviewer`, `Security Reviewer`)
| File | Load When | Covers |
| --- | --- | --- |
| [architecture/overview.md](./architecture/overview.md) | Any architecture, system, or security task | Branches (`main` vs `standalone`), real target scale, security baseline, explicit anti-patterns to avoid, and long-term evolution radar (*"qué ver a la larga"*). |
| [architecture/frontend.md](./architecture/frontend.md) | `component` is `frontend` or `shared-contract` | Exact `frontend/src/` Ports & Adapters layout, domain ports, LocalStorage/Groq adapters, TanStack Query vs Zustand boundaries, routes, shared feedback primitives, and Vitest/RTL testing setup. |
| [architecture/backend.md](./architecture/backend.md) | `component` is `backend` or `shared-contract` | 11 Spring Modulith modules, hexagonal seams, approved compatibility-gate matrix, OpenAPI 3.1 / RFC 9457 / `expectedVersion` / `Idempotency-Key`, security, and operational posture. |

### Business Knowledge (`Business Analyst`, `Architect`, `QA Planner`, `Codebase Investigator`)
| File | Load When | Covers |
| --- | --- | --- |
| [business/overview.md](./business/overview.md) | Any business analysis, spec authoring, or product Q&A | Product vision, local-first vs Cloud postures, all 9 golden business invariants, and explicit Cloud MVP Non-Goals. |
| [business/frontend-product.md](./business/frontend-product.md) | Features touching existing UI/local-first product flows | Verified business behavior of all implemented capabilities (Projects, Tasks, Subtasks, Checklists, Tags, Members, Project/Global Kanban, Global Tasks, Dashboard, Onboarding/Demo, Settings/Backup, 4 AI features). |
| [business/cloud-domain.md](./business/cloud-domain.md) | Features touching Cloud MVP, tenancy, backend, BYOK, or migration | All 12 Cloud entities & invariants, roles (`OWNER`/`ADMIN`/`MEMBER`), max 20 memberships, invitations, Cloud AI BYOK human-review rules, 2-step `LocalDataImport` migration & cutover, and Phase 2–13 roadmap. |

---

## Distinction From Other Harness Layers
- **`.harness/engineering-standards.md`** → Universal, language-agnostic craft principles (portable to other projects).
- **`.harness/knowledge/`** *(this folder)* → Project-specific living business & architecture knowledge for TagsFlow AI.
- **`.harness/learnings/*.md`** → Concrete mistakes caught and deduplicated from real runs (`Learning Agent`).
- **`openspec/`** → Formal specifications, proposals, per-change designs, and executable tasks (Single Source of Truth).

## Maintenance Rule
- **Business Analyst** updates `.harness/knowledge/business/*.md` concisely whenever an approved product OpenSpec change introduces or modifies business rules.
- **Architect** updates `.harness/knowledge/architecture/*.md` concisely whenever an approved architectural OpenSpec change introduces or modifies technical patterns, modules, or stack decisions.
