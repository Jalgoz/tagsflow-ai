# TagsFlow AI — Guía Rápida del Agentic Engineering Harness

Manual de consulta rápida (en español) para tener siempre a la mano **todos los agentes, skills, conocimientos (*knowledge*), lecciones (*learnings*), scripts, hooks, evaluaciones y comandos** del harness de `Jalgoz/tagsflow-ai` (compatible con **Antigravity** y **Codex CLI**).

---

## 1. Dónde vive cada pieza

```text
tagsflow-ai/
├── AGENTS.md                           # Reglas permanentes globales (27 líneas)
├── frontend/AGENTS.md                  # Reglas permanentes React/TS (75 líneas)
├── backend/AGENTS.md                   # Reglas permanentes Java 17/Spring (75 líneas)
├── openspec/                           # Contratos formales (specs/, changes/, archive/)
├── .agents/
│   ├── skills/                         # 19 skills compartidas (Antigravity + Codex)
│   └── hooks.json                      # Guardrail PreToolUse de Antigravity
├── .codex/
│   ├── config.toml                     # Modelo default de Codex (Orchestrator)
│   └── agents/*.toml                   # 10 subagentes reales de Codex
├── .harness/
│   ├── README.md                       # ← Esta guía rápida
│   ├── context-map.md                  # Mapa de carga progresiva (7 capas + Context Firewall)
│   ├── engineering-standards.md        # Buenas prácticas universales portables (SOLID, DIP, DRY...)
│   ├── agents/*.md                     # Contratos senior canónicos de los 11 agentes
│   ├── knowledge/                      # Memoria viva del proyecto (Architecture + Business)
│   ├── learnings/                      # Errores aprendidos y deduplicados + proposals/
│   ├── evals/                          # process-rubric.md (0–100) + 5 agent-evals/
│   ├── schemas/                        # Esquemas JSON (state, metrics, review-report)
│   └── runs/                           # Logs y estado local por ejecución (gitignored)
├── scripts/harness/                    # Scripts deterministas Node.js (sin dependencias externas)
├── .github/workflows/harness-ci.yml    # CI ligero en GitHub Actions
└── docs/ai-workflow.md                 # Documentación pública del flujo agéntico
```

---

## 2. Catálogo de los 11 Agentes

| # | Agente | Rol | Antigravity | Codex | Permisos | Skills que usa | Knowledge que lee / actualiza | Learnings que lee / alimenta |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | **Orchestrator** | Coordina, clasifica (Routing Card 5 líneas), delega y aplica Finish Task | `inherit` *(UI)* | `gpt-6.1-terra` (`high`) | Coordinador (no implementa negocio ni auto-aprueba) | `dev-workflow`, `context-loading`, `spec-validation` | Lee `context-map.md` | Lee `orchestration.md` |
| 2 | **Codebase Investigator** | Q&A técnico: explica métodos, flujos, specs y consultas `SELECT` locales | `flash` | `gpt-6.1-terra` (`medium`) | **Solo lectura** (`read-only`) | `context-loading` | Lee `knowledge/README.md` → solo el slice relevante | — |
| 3 | **Business Analyst** | Indaga negocio, invariantes, Non-Goals y crea `proposal.md` + `specs/` en OpenSpec | `flash` | `gpt-6.1-terra` (`medium`) | Escribe solo `openspec/changes/` (`proposal`/`specs`) y `knowledge/business/` | `business-analysis`, `openspec-explore`, `openspec-propose` | Lee y actualiza `knowledge/business/{overview,frontend-product,cloud-domain}.md` | Lee `orchestration.md`; reporta `learningCandidate` a Learning Agent |
| 4 | **Architect** | Arquitectura pragmática (anti-sobreingeniería), didáctica, impacto, slices y rescate tras 2 fallos | `inherit` | `gpt-6.2-sol` (`xhigh`) | Escribe solo `openspec/changes/` (`design`/`tasks`) y `knowledge/architecture/` | `architecture-design` *(+ refs FE/BE)*, `openspec-propose`, `spec-validation` | Lee y actualiza `knowledge/architecture/{overview,frontend,backend}.md` + `engineering-standards.md` | Lee `frontend.md`/`backend.md`; reporta `learningCandidate` a Learning Agent |
| 5 | **QA Planner** | Matriz de pruebas por capa, casos borde/negativos, regresión y orden TDD | `inherit` | `gpt-6.1-terra` (`high`) | **Solo lectura** (`read-only`) | `qa-planning`, `context-loading` | Lee `business/overview.md` (si aplica) | Lee `testing.md` |
| 6 | **Implementation** | Implementa slices modulares (~1–3 archivos; 4–5 si acoplados) con TDD Red→Green→Refactor | `inherit` | `gpt-6.2-sol` (`medium`) | Escritura acotada al componente (`frontend/` o `backend/`) | `tdd-implementation` *(+ refs FE/BE)*, `context-loading`, `openspec-apply-change` | Lee `engineering-standards.md` | Lee `frontend.md` o `backend.md` + `testing.md` **antes de codear** |
| 7 | **Code Reviewer** | Audita `git diff` contra specs, fronteras, SOLID/DRY, librerías duplicadas y learnings | `inherit` | `gpt-6.2-sol` (`high`) | **Solo lectura estricta** (`read-only`) | `code-and-arch-review` *(+ checklists FE/BE)*, `context-loading` | Lee `engineering-standards.md` + `knowledge/architecture/` | Lee `frontend.md` o `backend.md` + `testing.md`; señala `LRN-*` y nuevos errores |
| 8 | **QA Tester** | Corre gates y tests con logs recortados (20–30 líneas), detecta regresiones y entrega guía manual | `flash` | `gpt-6-luna` (`xhigh`) | No edita código/tests; guarda logs en `.harness/runs/` | `qa-verification` | — | Lee `testing.md`; alimenta hallazgos a Learning Agent |
| 9 | **Security Reviewer** | Auditoría adversarial: IDOR, Keycloak BFF/CSRF, BYOK AES-256-GCM, zero-leak | `inherit` | `gpt-6.2-sol` (`high`) | **Solo lectura estricta** (`read-only`) | `security-review` | Lee `knowledge/architecture/overview.md` + `backend.md` | Lee `security.md`; todo `Blocker` dispara propuesta humana |
| 10 | **Process Evaluator** | Puntúa el cumplimiento del proceso (0–100) usando `process-rubric.md` (no lee código) | `flash` | `gpt-6.1-terra` (`low`) | **Solo lectura** (`read-only`, solo metadatos de run) | `workflow-evaluation` | — | Alimenta anomalías de flujo a `orchestration.md` |
| 11 | **Learning Agent** | Clasifica, valida, deduplica lecciones y redacta propuestas humanas en `proposals/` | `flash` | `gpt-6.1-terra` (`low`) | Escribe **solo** en `.harness/learnings/` (nunca modifica `AGENTS.md` sin tu OK) | `capture-learnings` | No duplica `knowledge/` | **Dueño único de escritura** de los 5 ledgers de `.harness/learnings/` |

---

## 3. Las 19 Skills compartidas (`.agents/skills/`)

### A. 12 Skills del Harness
1. **`dev-workflow`** — Clasificación dinámica, Routing Card de 5 líneas, multi-slice dispatch, reintentos/rescate Architect, recuperación `state.json` y Finish Task gate.
2. **`context-loading`** — Carga progresiva T1–T7, Context Firewall y detección de rutas/reglas obsoletas.
3. **`business-analysis`** — Preguntas de negocio, protección de invariantes, Non-Goals y disparo de OpenSpec.
4. **`architecture-design`** — Diseño pragmático didáctico + impacto + slices modulares. Referencias bajo demanda: `frontend-architecture.md` y `backend-architecture.md`.
5. **`qa-planning`** — Pirámide de pruebas (Vitest/RTL, JUnit 6, Spring Modulith, ArchUnit, Testcontainers PostgreSQL sin H2, WireMock) y orden TDD.
6. **`spec-validation`** — `openspec validate --all --strict` + trazabilidad Cloud MVP + detección de cambios ya aprobados.
7. **`tdd-implementation`** — Ciclo Red → Green → Refactor con consulta previa de learnings. Referencias bajo demanda: `frontend-react.md` y `backend-spring.md`.
8. **`code-and-arch-review`** — Auditoría estructurada (`APPROVED` / `CHANGES_REQUESTED`). Checklists bajo demanda: `frontend-checklist.md` y `backend-checklist.md`.
9. **`qa-verification`** — Ejecución con `run-trimmed.mjs`, cobertura de escenarios, regresión y **Manual Smoke-Test Guide** (3–5 pasos).
10. **`security-review`** — Checklist adversarial (IDOR, BFF/PKCE, CSRF, BYOK AES-256-GCM, zero-leak, concurrencia). Veredicto `PASS` / `BLOCKED`.
11. **`workflow-evaluation`** — Auditoría del proceso 0–100 contra `process-rubric.md` y observabilidad honesta.
12. **`capture-learnings`** — Deduplicación (`occurrences++`) y propuestas seguras en `.harness/learnings/proposals/`.

### B. 7 Skills oficiales de OpenSpec 2.3 (reutilizadas sin duplicar)
`openspec`, `openspec-explore`, `openspec-propose`, `openspec-update-change`, `openspec-apply-change`, `openspec-sync-specs`, `openspec-archive-change`.

---

## 4. Sistema de Memoria en 4 Capas (Sin duplicar ni mezclar)

| Capa | Ubicación | Qué guarda | Cuándo se actualiza |
| --- | --- | --- | --- |
| **1. Estándares universales** | `.harness/engineering-standards.md` | SOLID, DIP, DRY/reutilización, cero hardcodeo, inmutabilidad, cero librerías duplicadas, lecciones portables de arquitectura. | Solo cuando refines tu estándar personal (portable a otros proyectos). |
| **2. Knowledge del proyecto** | `.harness/knowledge/{architecture,business}/` | **Hechos duraderos de TagsFlow AI:** cómo está construido, patrones usados, radar Qué SÍ/Qué NO, las 9 invariantes, 12 entidades Cloud, evolución a largo plazo. | `Architect` / `Business Analyst` al aprobarse un cambio o descubrir cómo está hecho algo. |
| **3. Learnings (Lecciones)** | `.harness/learnings/{frontend,backend,security,testing,orchestration}.md` | **Errores o malas sugerencias que NO deben repetirse** (`LRN-*`). Al llegar a `occurrences >= 2` (o `1` en Blocker de seguridad), crea una propuesta humana en `proposals/`. | `Learning Agent` al cierre de cada run (deduplicando siempre). |
| **4. Contratos formales** | `openspec/` | Specs canónicas (`specs/`), cambios activos (`changes/`) e historial (`archive/`). | Flujo formal de OpenSpec con aprobación humana. |

> **Regla rápida Knowledge vs Learnings:** si un agente sugiere un ORM y descubre que el proyecto no usa ORM, actualiza `knowledge/` con lo que sí usa el proyecto **y** dispara un `learningCandidate` para que `learnings/` registre *"nunca volver a sugerir ORM aquí"*.

---

## 5. Flujo, Ahorro de Tokens y Guardrails

- **Context Firewall:** solo `Orchestrator` ve el chat completo. Cada subagente arranca con ventana limpia recibiendo únicamente su **Context Packet** (sin cruzar referencias de React en tareas Java ni viceversa).
- **Escalera de reintentos:** Fallo 1 → vuelve a `Implementation` · Fallo 2 → si es técnico sube **1 vez a `Architect`**; si es negocio/seguridad/fallback de versión → **STOP y consulta humana** · Fallo 3 → **STOP obligatorio**.
- **Aprobación humana obligatoria:** aprobar nuevos specs/diseños, cambios críticos de seguridad, fallbacks de matriz (`Spring Boot 4.1.x → 4.0.5`), promover learnings a `AGENTS.md`/guardrails, y hacer merge/push a `main` o `standalone`.
- **Bloqueos automáticos (`.agents/hooks.json` + `hook-guard.mjs`):** `deny` en commits/push a `main`/`standalone`, `force-push`, `rm -rf /` / borrar `.git`, y lectura/edición/shell de `.env*` (permitiendo `.env.example`).

---

## 6. Comandos y Evaluaciones del día a día

```powershell
# Correr gates deterministas según rutas tocadas (secretos, OpenSpec, harness, FE/BE)
node scripts/harness/check-gates.mjs

# Correr TODOS los gates del monorepo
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

---

## 7. Prompts rápidos para empezar a usarlo

- **Preguntar sobre código / flujos / DB (solo lectura):**
  > *"Usa `Codebase Investigator` para explicarme cómo funciona el borrado de miembros en frontend y qué archivos toca."*
- **Retomar una tarea aprobada de OpenSpec (salta BA y Architect):**
  > *"Actúa como `Orchestrator` siguiendo `.harness/agents/orchestrator.md` y ejecuta la sección 1 (`1.1`–`1.4`) de `establish-backend-foundation`."*
- **Diseñar una funcionalidad nueva desde cero:**
  > *"Actúa como `Orchestrator` siguiendo `.harness/agents/orchestrator.md`: quiero agregar [idea nueva]. Empieza con `Business Analyst`."*

---

## 8. Qué puede fallar en la práctica (y cómo resolverlo)

1. **IDs de modelos en Codex (`gpt-6-luna`, `gpt-6.1-terra`, `gpt-6.2-sol`):** si tu plan/versión de Codex usa otros nombres exactos de modelo o no soporta `xhigh` en alguno, ajusta `model` / `model_reasoning_effort` en `.codex/config.toml` + `.codex/agents/*.toml` y su par `codex_model` / `codex_reasoning_effort` en `.harness/agents/*.md` (`validate-harness.mjs` verifica que nunca se desincronicen).
2. **Docker Desktop apagado:** Testcontainers PostgreSQL y Docker Compose fallarán en Fase 2 hasta abrir Docker Desktop.
3. **`frontend/node_modules` sin instalar:** al tocar `frontend/` o correr `check-gates.mjs --all`, el gate fallará rápido pidiendo `npm ci` dentro de `frontend/`.
4. **Hook estricto con `.env`:** cualquier comando de terminal que contenga literalmente `.env` (salvo `.env.example`) será bloqueado por `hook-guard.mjs` a propósito.
5. **Activación automática en Antigravity y Codex:** la directiva siempre activa en el `AGENTS.md` raíz hace que tanto Antigravity como Codex arranquen automáticamente en modo `Orchestrator` (enviando preguntas de código a `Codebase Investigator` y tareas de cambio al pipeline con subagentes reales) sin que tengas que recordárselo en cada chat.
