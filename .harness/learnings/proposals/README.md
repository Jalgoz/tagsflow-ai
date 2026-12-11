# Learning Promotion Proposals

This directory stores human-reviewable proposals created by **Learning Agent** when a verified learning in `.harness/learnings/*.md`:
- reaches `occurrences >= 2`, **OR**
- is a `Blocker` security finding (`LRN-SEC-*`).

## Governance Rule
- **No agent may auto-apply a proposal** to `AGENTS.md`, `.agents/skills/`, `.agents/hooks.json`, or CI workflows.
- Each proposal (`PROP-<LRN-ID>.md`) states:
  1. Source learning ID and evidence runs.
  2. Exact target file and proposed change.
  3. Why promoting it prevents recurrence.
  4. Status (`awaiting_human_approval` | `approved_and_applied` | `rejected`).
