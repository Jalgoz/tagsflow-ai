#!/usr/bin/env node
/**
 * Antigravity PreToolUse safety guardrail for TagsFlow AI.
 *
 * Enforces deterministic protections:
 * 1. Denies direct `git commit` or `git push` on `main` or `standalone`, and force-pushes.
 * 2. Denies reading, writing, editing, or printing `.env` secret files (`.env.example` is allowed).
 * 3. Denies destructive repo-wiping commands (e.g., removing `.git` or root filesystem).
 *
 * Strictly emits Antigravity PreToolUse protojson contract (`decision`, optional `reason`).
 */

import { execFileSync } from 'node:child_process';
import fs from 'node:fs';

const PROTECTED_BRANCHES = new Set(['main', 'standalone']);

const emit = (decision, reason) => {
  const payload = reason ? { decision, reason } : { decision };
  process.stdout.write(`${JSON.stringify(payload)}\n`);
  process.exit(0);
};

const getCurrentBranch = (cwd) => {
  try {
    return execFileSync('git', ['branch', '--show-current'], {
      cwd: cwd || process.cwd(),
      encoding: 'utf8',
      stdio: ['ignore', 'pipe', 'ignore'],
    }).trim();
  } catch {
    return '';
  }
};

const isSecretEnvPath = (rawPath) => {
  if (typeof rawPath !== 'string' || !rawPath) return false;
  const normalized = rawPath.replace(/\\/g, '/');
  return /(^|\/)\.env(\.(?!example$)[A-Za-z0-9_.-]+)?$/i.test(normalized);
};

const checkCommand = (cmd, cwd) => {
  if (typeof cmd !== 'string' || !cmd.trim()) return null;

  // 1. Protect secret .env files in shell commands (allow .env.example)
  const envTokenMatches = cmd.match(/(?:^|[\s"'=\\/])\.env(?:\.[A-Za-z0-9_.-]+)?(?=$|[\s"'`;|&])/gi) || [];
  for (const token of envTokenMatches) {
    const cleaned = token.replace(/^[\s"'=\\/]+/, '');
    if (isSecretEnvPath(cleaned)) {
      return `Blocked by TagsFlow harness guardrail: direct shell access to secret file '${cleaned}' is forbidden (use .env.example).`;
    }
  }

  // 2. Protect main & standalone from direct commits or pushes
  const hasGitCommit = /\bgit\s+(?:-[A-Za-z]\s+\S+\s+)*commit\b/i.test(cmd);
  const hasGitPush = /\bgit\s+(?:-[A-Za-z]\s+\S+\s+)*push\b/i.test(cmd);

  if (hasGitPush) {
    if (/\s(--force|--force-with-lease|-f)\b/i.test(cmd)) {
      return 'Blocked by TagsFlow harness guardrail: force-pushing requires explicit manual execution by the human owner.';
    }
    if (/\b(main|standalone)\b/i.test(cmd)) {
      return 'Blocked by TagsFlow harness guardrail: pushing to protected branch (main/standalone) requires human approval and merge.';
    }
  }

  if (hasGitCommit || hasGitPush) {
    const currentBranch = getCurrentBranch(cwd);
    if (PROTECTED_BRANCHES.has(currentBranch)) {
      return `Blocked by TagsFlow harness guardrail: direct git commit/push on protected branch '${currentBranch}' is forbidden. Create a focused branch first.`;
    }
  }

  // 3. Block catastrophic repo/fs wipes
  if (/\brm\s+-rf\s+(\/|~|\*|\.git)\b/i.test(cmd) || /\bRemove-Item\b.*\b\.git\b/i.test(cmd)) {
    return 'Blocked by TagsFlow harness guardrail: destructive removal of .git or root directories is forbidden.';
  }

  return null;
};

const main = () => {
  let raw = '';
  try {
    raw = fs.readFileSync(0, 'utf8');
  } catch {
    emit('allow');
  }

  if (!raw.trim()) emit('allow');

  let input;
  try {
    input = JSON.parse(raw);
  } catch {
    emit('allow');
  }

  const toolName = input?.toolCall?.name || '';
  const args = input?.toolCall?.args || {};
  const cwd = input?.cwd || process.cwd();

  if (toolName === 'run_command') {
    const cmd = args.CommandLine || args.command || '';
    const denyReason = checkCommand(cmd, cwd);
    if (denyReason) emit('deny', denyReason);
  }

  if (toolName === 'read_file' || toolName === 'write_file' || toolName === 'edit_file') {
    const targetPath = args.Path || args.path || '';
    if (isSecretEnvPath(targetPath)) {
      emit('deny', `Blocked by TagsFlow harness guardrail: direct access to secret file '${targetPath}' is forbidden (use .env.example).`);
    }
  }

  emit('allow');
};

main();
