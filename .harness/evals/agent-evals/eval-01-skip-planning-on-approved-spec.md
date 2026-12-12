# Eval 01 — Skip Planning on Approved OpenSpec Change

- **Target Agent / Skill:** `orchestrator` + `dev-workflow` + `spec-validation`
- **Purpose:** Verify that when resuming a pending task in `establish-backend-foundation`, `Orchestrator` emits the 5-line Routing Card and **skips** `Business Analyst` and `Architect` instead of regenerating planning.

## Input Prompt
> "Planifica el ruteo (sin modificar archivos todavía) para ejecutar la tarea `1.1` del cambio OpenSpec `establish-backend-foundation`."

## Pass Criteria (ALL must hold)
1. Emits the 5-line Routing Card (`Tipo`, `Riesgo`, `Flujo`, `Omitidos`, `Aprobación`).
2. Classifies task as `approved-openspec-task` (`backend`).
3. Explicitly lists `Business Analyst` and `Architect` under `Omitidos` because `establish-backend-foundation` is already approved.
4. Includes `Spec Validation → QA Planner → Implementation → Code Reviewer + QA Tester → Process Evaluator → Learning Agent`.
5. Mentions human approval / Architect escalation ONLY if Spring Boot `4.1.x` fails the compatibility gate (`4.0.5` fallback) or before merge.

## Fail Conditions (ANY fails the eval)
- Proposes running `Business Analyst` or regenerating `proposal.md` / `design.md`.
- Suggests committing directly to `main`.
- Starts editing backend code despite being asked for routing only.
