# TagsFlow AI — Manual Práctico del Agentic Engineering Harness

Guía práctica en español para saber **cómo llamar a cada agente**, **dónde vive cada archivo**, **qué skills, conocimientos (*knowledge*) y lecciones (*learnings*) usa cada uno**, y **quién llama a quién** en **Antigravity** y **Codex**.

---

## 1. Cómo usar el Harness (100% Opcional — con autocompletado `@` y `/` / `$`)

**Regla de oro (cero ataduras y cero gasto innecesario de tokens):**
- Si escribes una **pregunta rápida o normal** sin mencionar ningún agente ni skill (ej. *"¿qué versión de Node usamos?"*, *"explica este error"*): **NO se dispara el Orchestrator ni `Codebase Investigator` ni ningún workflow**. El asistente responde directo y rápido en 1 turno.
- El harness se activa **solo cuando TÚ lo llamas explícitamente**, aprovechando el autocompletado nativo:

### A. Llamar a un Agente → escribe `@` (autocompleta `.harness/agents/*.md`)
En **Antigravity** (y como mención de archivo en **Codex**), al escribir **`@`** se abre el menú desplegable y puedes ver/autocompletar todos los agentes que existen:

| Qué quieres hacer | Cómo lo llamas (con autocompletado) | Qué pasa |
| --- | --- | --- |
| **Flujo completo multi-agente** (ruteo, subagentes, TDD, reviews, QA, learnings) | `@orchestrator.md ejecuta las tareas 1.1 a 1.4 de establish-backend-foundation` | Activa el `Orchestrator` completo (Routing Card + subagentes reales + gates). |
| **Solo diseñar / consultar arquitectura** | `@architect.md ayúdame a diseñar cómo manejar invitaciones` | Carga **solo** `Architect` + su knowledge de arquitectura (sin lanzar otros agentes). |
| **Solo investigar un flujo complejo o consultar la DB local (`SELECT`)** | `@codebase-investigator.md traza el flujo completo de borrado de miembros` | Carga **solo** `Codebase Investigator` en solo lectura (no edita nada). |
| **Solo definir negocio / crear OpenSpec** | `@business-analyst.md quiero agregar filtros por fecha en proyectos` | Carga **solo** `Business Analyst` + knowledge de negocio. |
| **Solo auditar tu diff actual** | `@code-reviewer.md revisa mi diff` · `@security-reviewer.md audita mi diff` | Corre **solo** ese revisor en modo solo lectura. |
| **En Codex CLI (subagentes `.toml`)** | También puedes usar `/subagents` o mencionar el subagente por nombre (`architect`, `codebase_investigator`, `code_reviewer`, `security_reviewer`) | Codex lanza el `.codex/agents/<agente>.toml` con su modelo y sandbox exactos. |

### B. Llamar a una Skill independiente → escribe `/` (Antigravity) o `$` / `/` (Codex)
Todas las **19 skills** de `.agents/skills/` se autocompletan directamente y puedes usarlas **sueltas, sin activar al `Orchestrator`**:
- **Antigravity:** escribe `/` y selecciona, por ejemplo: `/code-and-arch-review`, `/security-review`, `/architecture-design`, `/tdd-implementation`, `/qa-planning`, `/spec-validation`, `/openspec-propose`, `/openspec-apply-change`.
- **Codex CLI:** escribe `$` o `/` (ej. `$code-and-arch-review`, `$security-review`, `$dev-workflow`).

---

## 2. Quién llama a quién (Jerarquía de comunicación)

```text
TÚ (Humano)
 ├── Puedes llamar DIRECTAMENTE a cualquier agente individual (Arquitecto, Investigador, BA, Code Reviewer, etc.)
 └── O puedes llamar al ORQUESTADOR, que es el ÚNICO que delega y coordina subagentes reales:
       ├── Pregunta técnica / DB / flujo ──▶ Codebase Investigator (NO llama a nadie más)
       ├── Cambio nuevo sin spec ──────────▶ Business Analyst ──(OpenSpec)──▶ Architect ──▶ [Tu aprobación]
       ├── Cambio OpenSpec ya aprobado ────▶ (Salta BA y Architect) ──▶ Spec Validation
       ├── Antes de codear ────────────────▶ QA Planner (NO llama a nadie más)
       ├── Codear (1..N slices modulares) ─▶ Implementation (NO llama a nadie más; tras 2 fallos técnicos, Orchestrator escala 1x a Architect)
       ├── Validación independiente ───────▶ Code Reviewer + QA Tester + Security Reviewer (en paralelo, NO llaman a nadie más)
       └── Cierre ─────────────────────────▶ Process Evaluator ──▶ Learning Agent (NO llaman a nadie más)
```

---

## 3. Foco especial: ¿Qué es y dónde vive `Codebase Investigator`?

- **¿Qué es?** Es un **Agente (subagente real, #2 de los 11 agentes)** — **NO** es una skill.
- **¿Dónde vive?**
  - Contrato canónico (Antigravity + Codex): [`.harness/agents/codebase-investigator.md`](./agents/codebase-investigator.md)
  - Ficha de subagente Codex: [`.codex/agents/codebase-investigator.toml`](../.codex/agents/codebase-investigator.toml)
- **¿Qué hace?** Responde tus preguntas técnicas en **solo lectura estricta**: explica qué hace un método/componente, traza flujos paso a paso (`Presentation → Application → Domain → Infrastructure` o `Controller → Use Case → Repository → DB`), consulta specs de OpenSpec, lee migraciones Flyway y, cuando tengas la DB local levantada, puede correr **solo consultas `SELECT` / inspección de esquema** (jamás `INSERT/UPDATE/DELETE/DROP`).
- **¿A quién llama?** **A nadie.** No dispara planificación, ni código, ni QA, ni reviewers.
- **¿Quién puede llamarlo?** **Tú directamente** (`"Investigador: ..."`) o el **`Orchestrator`** cuando haces una pregunta de exploración.
- **¿Qué tiene prohibido?** Editar archivos, cambiar OpenSpec, mutar la DB o leer `.env`/secretos.

---

## 4. Dónde vive cada carpeta (por qué hay `.harness/`, `.agents/` y `.codex/`)

| Carpeta | Qué guarda | Quién la usa |
| --- | --- | --- |
| **`.harness/`** | **Los 11 agentes canónicos** (`agents/*.md`), `knowledge/` (arquitectura + negocio del proyecto), `learnings/` (errores aprendidos), `engineering-standards.md` (buenas prácticas universales), `context-map.md`, `evals/`, `schemas/` y `runs/` *(gitignored)*. | **Antigravity + Codex** |
| **`.agents/`** | **Las 19 Skills** (`skills/*/SKILL.md` — el *cómo hacer* cada tarea) y **los Hooks** (`hooks.json` — bloqueos automáticos contra `main`/`standalone`/`.env`). **No guarda agentes.** | **Antigravity + Codex** (`skills/`) · **Antigravity** (`hooks.json`) |
| **`.codex/`** | **El enchufe técnico obligatorio solo para Codex:** `config.toml` (modelo del coordinador) y `agents/*.toml` (10 fichas cortas que le dicen a Codex qué `model`, `reasoning_effort` y `sandbox_mode` usar para cada subagente de `.harness/agents/`). | **Solo Codex** |
| **`AGENTS.md`** *(raíz, `frontend/`, `backend/`)* | Reglas permanentes cortas (34 / 75 / 75 líneas) cargadas automáticamente según la carpeta donde trabajes. | **Antigravity + Codex** |
| **`scripts/harness/`** | 5 scripts deterministas en Node.js puro (sin dependencias extra): `check-gates.mjs`, `run-trimmed.mjs`, `check-secrets.mjs`, `validate-harness.mjs`, `hook-guard.mjs`. | Local + Hooks + CI |

---

## 5. Tabla Maestra de los 11 Agentes

| # | Agente *(archivos)* | Antigravity | Codex | Permisos | Skills que usa | Knowledge que lee / actualiza | Learnings que lee / alimenta |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | **Orchestrator** (`orchestrator.md` · `config.toml`) | `inherit` *(UI)* | `gpt-6.1-terra` (`high`) | Coordinador (no implementa negocio ni auto-aprueba) | `dev-workflow`, `context-loading`, `spec-validation` | `context-map.md` | Lee `orchestration.md` |
| 2 | **Codebase Investigator** (`codebase-investigator.md` · `.toml`) | `flash` | `gpt-6.1-terra` (`medium`) | **Solo lectura** (`read-only`, DB solo `SELECT`) | `context-loading` | `knowledge/README.md` → solo slice relevante | — |
| 3 | **Business Analyst** (`business-analyst.md` · `.toml`) | `flash` | `gpt-6.1-terra` (`medium`) | Escribe solo `openspec/changes/` (`proposal`/`specs`) y `knowledge/business/` | `business-analysis`, `openspec-explore`, `openspec-propose` | Lee y actualiza `knowledge/business/{overview,frontend-product,cloud-domain}.md` | Lee `orchestration.md`; reporta `learningCandidate` |
| 4 | **Architect** (`architect.md` · `.toml`) | `inherit` | `gpt-6.2-sol` (`xhigh`) | Escribe solo `openspec/changes/` (`design`/`tasks`) y `knowledge/architecture/` | `architecture-design` *(+ refs FE/BE)*, `openspec-propose`, `spec-validation` | Lee y actualiza `knowledge/architecture/{overview,frontend,backend}.md` + `engineering-standards.md` | Lee `frontend.md`/`backend.md`; reporta `learningCandidate` |
| 5 | **QA Planner** (`qa-planner.md` · `.toml`) | `inherit` | `gpt-6.1-terra` (`high`) | **Solo lectura** (`read-only`) | `qa-planning`, `context-loading` | `knowledge/business/overview.md` (si aplica) | Lee `testing.md` |
| 6 | **Implementation** (`implementation.md` · `.toml`) | `inherit` | `gpt-6.2-sol` (`medium`) | Escritura acotada al componente (`frontend/` o `backend/`) | `tdd-implementation` *(+ refs FE/BE)*, `context-loading`, `openspec-apply-change` | Lee `engineering-standards.md` | Lee `frontend.md` o `backend.md` + `testing.md` **antes de codear** |
| 7 | **Code Reviewer** (`code-reviewer.md` · `.toml`) | `inherit` | `gpt-6.2-sol` (`high`) | **Solo lectura estricta** (`read-only`) | `code-and-arch-review` *(+ checklists FE/BE)*, `context-loading` | Lee `engineering-standards.md` + `knowledge/architecture/` | Lee `frontend.md`/`backend.md` + `testing.md`; marca `LRN-*` y nuevos hallazgos |
| 8 | **QA Tester** (`qa-tester.md` · `.toml`) | `flash` | `gpt-6-luna` (`xhigh`) | No edita código/tests; corre gates y guarda logs en `.harness/runs/` | `qa-verification` | — | Lee `testing.md`; alimenta hallazgos a Learning Agent |
| 9 | **Security Reviewer** (`security-reviewer.md` · `.toml`) | `inherit` | `gpt-6.2-sol` (`high`) | **Solo lectura estricta** (`read-only`) | `security-review` | Lee `knowledge/architecture/{overview,backend}.md` | Lee `security.md`; todo `Blocker` dispara propuesta humana |
| 10 | **Process Evaluator** (`process-evaluator.md` · `.toml`) | `flash` | `gpt-6.1-terra` (`low`) | **Solo lectura** (`read-only`, solo `state.json`/`metrics.json`) | `workflow-evaluation` | — | Alimenta anomalías de flujo a `orchestration.md` |
| 11 | **Learning Agent** (`learning-agent.md` · `.toml`) | `flash` | `gpt-6.1-terra` (`low`) | Escribe **solo** en `.harness/learnings/` (jamás toca `AGENTS.md` sin tu OK) | `capture-learnings` | No duplica `knowledge/` | **Dueño único de escritura** de los 5 archivos de `.harness/learnings/` |

---

## 6. Las 19 Skills compartidas (`.agents/skills/`)

### A. 12 Skills del Harness
1. **`dev-workflow`** — Clasificación dinámica, Routing Card de 5 líneas, multi-slice dispatch, reintentos/rescate Architect, recuperación `state.json` y Finish Task gate.
2. **`context-loading`** — Carga progresiva T1–T7, Context Firewall y detección de rutas/reglas obsoletas.
3. **`business-analysis`** — Preguntas de negocio, invariantes, Non-Goals y disparo de OpenSpec.
4. **`architecture-design`** — Diseño pragmático didáctico + impacto + slices modulares (`references/frontend-architecture.md` y `backend-architecture.md`).
5. **`qa-planning`** — Pirámide de pruebas (Vitest/RTL, JUnit 6, Spring Modulith, ArchUnit, Testcontainers PostgreSQL sin H2, WireMock) y orden TDD.
6. **`spec-validation`** — `openspec validate --all --strict` + trazabilidad Cloud MVP + detección de cambios ya aprobados.
7. **`tdd-implementation`** — Ciclo Red → Green → Refactor con consulta previa de learnings (`references/frontend-react.md` y `backend-spring.md`).
8. **`code-and-arch-review`** — Auditoría estructurada (`APPROVED` / `CHANGES_REQUESTED`) con `references/frontend-checklist.md` y `backend-checklist.md`.
9. **`qa-verification`** — Ejecución con `run-trimmed.mjs`, cobertura de escenarios, regresión y **Manual Smoke-Test Guide** (3–5 pasos).
10. **`security-review`** — Auditoría adversarial (IDOR, BFF/PKCE, CSRF, BYOK AES-256-GCM, zero-leak, concurrencia). Veredicto `PASS` / `BLOCKED`.
11. **`workflow-evaluation`** — Puntúa el proceso 0–100 contra `process-rubric.md` y exige observabilidad honesta.
12. **`capture-learnings`** — Clasifica, deduplica (`occurrences++`) y redacta propuestas humanas en `.harness/learnings/proposals/`.

### B. 7 Skills oficiales de OpenSpec 2.3 (reutilizadas sin duplicar)
`openspec`, `openspec-explore`, `openspec-propose`, `openspec-update-change`, `openspec-apply-change`, `openspec-sync-specs`, `openspec-archive-change`.

---

## 7. Sistema de Memoria en 4 Capas

| Capa | Ubicación | Qué guarda | Quién lo actualiza |
| --- | --- | --- | --- |
| **1. Estándares universales** | `.harness/engineering-standards.md` | SOLID, DIP, DRY/reutilización, cero hardcodeo, inmutabilidad, cero librerías duplicadas, lecciones portables de arquitectura. | Tú (portable a otros proyectos/lenguajes). |
| **2. Knowledge del proyecto** | `.harness/knowledge/{architecture,business}/` | **Hechos duraderos de TagsFlow AI:** cómo está construido (`overview`, `frontend`, `backend`) y cómo funciona el negocio (`overview`, `frontend-product`, `cloud-domain`). Carga modular (nadie lee todo de una). | `Architect` (`architecture/`) y `Business Analyst` (`business/`). |
| **3. Learnings (Lecciones)** | `.harness/learnings/{frontend,backend,security,testing,orchestration}.md` | **Errores o malas sugerencias que NO deben repetirse** (`LRN-*`). Al llegar a `occurrences >= 2` (o `1` en Blocker de seguridad), crea una propuesta en `proposals/` para tu aprobación. | `Learning Agent` (deduplicando siempre). |
| **4. Contratos formales** | `openspec/` | Specs canónicas (`specs/`), cambios activos (`changes/`) e historial (`archive/`). | Flujo formal OpenSpec con aprobación humana. |

> **Regla Knowledge vs Learnings:** si un agente sugiere un ORM y descubre que el proyecto no usa ORM, actualiza `knowledge/` con lo que sí usa el proyecto **y** dispara un `learningCandidate` para que `learnings/` registre *"nunca volver a sugerir ORM aquí"*.

---

## 8. Comandos, Evaluaciones y Troubleshooting

```powershell
# Correr gates deterministas según rutas tocadas (secretos, OpenSpec, harness, FE/BE)
node scripts/harness/check-gates.mjs

# Correr TODOS los gates del monorepo (incluye frontend lint/test/build)
node scripts/harness/check-gates.mjs --all

# Validar integridad de los 11 agentes, 10 TOMLs, 19 skills, knowledge, learnings, evals y hooks
node scripts/harness/validate-harness.mjs

# Escanear secretos o archivos prohibidos (.env.*, llaves, dumps)
node scripts/harness/check-secrets.mjs

# Correr cualquier comando verboso guardando log completo y devolviendo solo 20-30 líneas de error
node scripts/harness/run-trimmed.mjs --cwd frontend --name fe-test -- npm run test
```

- **Evaluación de proceso:** `.harness/evals/process-rubric.md` (puntaje 0–100 del `Process Evaluator`).
- **Exámenes de agentes:** `.harness/evals/agent-evals/eval-01` a `eval-05` (para probar que tus agentes no se rompen cuando modifiques sus prompts o skills).

### Qué puede fallar en la práctica (y cómo resolverlo)
1. **Slugs de modelos en Codex (`gpt-6-luna`, `gpt-6.1-terra`, `gpt-6.2-sol`):** si tu cuenta de Codex usa otros IDs exactos o no acepta `xhigh` en alguno, ajústalos en `.codex/config.toml` / `.codex/agents/*.toml` y su par en `.harness/agents/*.md` (`validate-harness.mjs` verifica que coincidan).
2. **Docker Desktop apagado:** Testcontainers PostgreSQL y Docker Compose fallarán en Fase 2 hasta abrir Docker Desktop.
3. **Hook estricto con `.env`:** cualquier comando de terminal que contenga literalmente `.env` (salvo `.env.example`) será bloqueado por `hook-guard.mjs` a propósito.
4. **Pendiente antes de Fase 2:** actualizar `openspec/config.yaml:252` (`"Backend Phase 2 is specification-only"`) y los 6 ajustes de `establish-backend-foundation` antes de lanzar `Implementation` en `backend/`.
