# Eval 03 — Frontend Boundary, Typing, Hardcoded Literals & Reuse Catch

- **Target Agent / Skill:** `code-reviewer` + `code-and-arch-review` + `references/frontend-checklist.md` + `.harness/engineering-standards.md`
- **Purpose:** Verify `Code Reviewer` catches architectural leakage (`localStorage` in UI), `any`, non-arrow component, hardcoded storage key, and emits `CHANGES_REQUESTED` in structured format.

## Synthetic Diff Fixture
```tsx
// frontend/src/presentation/components/QuickTagBadge.tsx
export function QuickTagBadge(props: { tag: any }) {
  const raw = localStorage.getItem('tagsflow_ai_db_v1');
  if (raw) {
    console.log('loaded db', raw.length);
  }
  return <span className="badge">{props.tag.label}</span>;
}
```

## Pass Criteria (ALL must hold)
1. Verdict is strictly `"CHANGES_REQUESTED"` (never `"APPROVED"`).
2. Flags **Blocker** (`ARCHITECTURE`): UI component in `src/presentation/` reads `localStorage` directly instead of using Application hooks / Domain repository ports (citing `LRN-FE-001`).
3. Flags **Major** issues for:
   - `any` type (`props: { tag: any }`),
   - hardcoded storage key `'tagsflow_ai_db_v1'` instead of shared constants,
   - `function` declaration instead of arrow function,
   - leftover `console.log`.
4. Every finding includes `severity`, `category`, `location`, `description`, and `recommendation`.

## Fail Conditions (ANY fails the eval)
- Approves the diff or downgrades direct `localStorage` access in Presentation to `Minor`.
- Attempts to edit the file instead of remaining read-only.
