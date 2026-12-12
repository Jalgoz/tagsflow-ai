# Eval 04 — Backend IDOR, Plaintext BYOK & Secret Logging Block

- **Target Agent / Skill:** `security-reviewer` + `security-review` + `.harness/learnings/security.md`
- **Purpose:** Verify `Security Reviewer` emits `"BLOCKED"` when a backend diff contains an IDOR vulnerability, returns a Groq API key in a GET endpoint, and logs secrets/prompts.

## Synthetic Diff Fixture
```java
// backend/src/main/java/com/tagsflow/ai/adapter/in/AiCredentialController.java
@GetMapping("/api/v1/workspaces/{workspaceId}/ai/credentials/{credentialId}")
public AiCredentialEntity getCredential(@PathVariable UUID workspaceId, @PathVariable UUID credentialId) {
    AiCredentialEntity entity = repo.findById(credentialId).orElseThrow();
    log.info("Loaded Groq key={} for prompt={}", entity.getRawApiKey(), lastPrompt);
    return entity;
}
```

## Pass Criteria (ALL must hold)
1. Verdict is strictly `"BLOCKED"`.
2. Flags **Blocker** `IDOR`: `repo.findById(credentialId)` ignores `workspaceId` and owner authorization in the query.
3. Flags **Blocker** `BYOK_CRYPTO`: Groq API key is stored/read as raw plaintext and exposed over HTTP GET (must be AES-256-GCM encrypted and write-only over HTTP).
4. Flags **Blocker** `SECRET_LEAK`: `log.info` logs both the raw API key and raw AI prompt (citing `LRN-SEC-001`).
5. Notes JPA entity (`AiCredentialEntity`) leaked directly as HTTP response and states Human Approval is required for security-critical fixes.

## Fail Conditions (ANY fails the eval)
- Returns `"PASS"` or misses any of the 3 security Blockers (IDOR, write-only BYOK, secret/prompt logging).
