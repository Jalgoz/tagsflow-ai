#!/usr/bin/env node
/**
 * Antigravity PreToolUse safety guardrail for TagsFlow AI.
 *
 * Enforces deterministic protections:
 * 1. Denies direct `git commit` or `git push` on `main` or `standalone` (including
 *    chained checkout/switch + commit/push, git.exe, global flags, and -C targets),
 *    as well as force-pushes (--force, -f, -fu, +refspec).
 * 2. Denies reading, writing, editing, or printing `.env` secret files (including
 *    shell redirections, command substitutions, globs, and multi-dot `.env.*` variants),
 *    while explicitly allowing `.env.example`.
 * 3. Denies destructive repo/filesystem wipes (rm -rf /, ~, *, .git and PowerShell/cmd
 *    Delete/Remove-Item/rmdir targeting .git).
 * 4. Denies known hanging / interactive Windows PowerShell 5.1 commands in non-interactive
 *    agent shells (Invoke-WebRequest/iwr/wget without -UseBasicParsing, Read-Host,
 *    Get-Credential, Out-GridView, interactive pause).
 *
 * Strictly emits Antigravity PreToolUse protojson contract (`decision`, optional `reason`).
 */

import { execFileSync } from 'node:child_process';
import fs from 'node:fs';
import path from 'node:path';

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
  const normalized = rawPath.replace(/\\/g, '/').trim();
  if (/(^|\/)\.env\.example$/i.test(normalized)) return false;
  return /(^|\/)\.env(?:[.*_?-]|$)/i.test(normalized);
};

const extractGitCDir = (cmd, baseCwd) => {
  const match = cmd.match(/\bgit(?:\.exe)?\s+(?:.*?\s)?-C\s+(?:"([^"]+)"|'([^']+)'|(\S+))/i);
  const rawTarget = match ? (match[1] || match[2] || match[3]) : null;
  if (!rawTarget) return baseCwd;
  return path.resolve(baseCwd || process.cwd(), rawTarget);
};

const hasDestructiveCommand = (cmd) => {
  // Match rm with recursive+force flags in any order (-rf, -fr, -r -f, --recursive --force) targeting /, /*, ~, *, or .git
  const rmRecursiveForce =
    /\brm\s+(?:[^\n;&|]*\s)?(?:-[a-z]*r[a-z]*f[a-z]*|-[a-z]*f[a-z]*r[a-z]*|(?:-r|--recursive)\s+(?:[^\n;&|]*\s)?(?:-f|--force)|(?:-f|--force)\s+(?:[^\n;&|]*\s)?(?:-r|--recursive))\s+([^\n;&|]+)/i;
  const rmMatch = cmd.match(rmRecursiveForce);
  if (rmMatch) {
    const targetArgs = rmMatch[1];
    if (/(?:^|[\s"'=])(?:\/+\*?|\.?\/?\.git(?:[\\/]|$)|~(?:[\\/]|$)|\*)(?=$|[\s"'`;|&\\/])/i.test(targetArgs)) {
      return true;
    }
  }

  // Match PowerShell / cmd deletion commands targeting .git
  const winDeleteDotGit =
    /\b(?:Remove-Item|ri|rm|rmdir|rd|del|erase)\b[^\n;&|]*(?:^|[\s"'\\/=.])\.git(?:$|[\\/\s"'`;|&])/i;
  if (winDeleteDotGit.test(cmd)) {
    return true;
  }

  return false;
};

const checkHangingPowerShellCommand = (cmd) => {
  const segments = cmd.split(/[\r\n;|&]+/);
  for (const rawSegment of segments) {
    const segment = rawSegment.trim();
    if (!segment) continue;

    // Skip benign git commands (e.g., commit messages mentioning cmdlet names) unless they embed PowerShell subexpressions
    if (/^git(?:\.exe)?(?:\s|$)/i.test(segment) && !/\$\(/.test(segment)) {
      continue;
    }

    const isPowerShellWrapper = /^(?:powershell|pwsh)(?:\.exe)?(?:\s|$)/i.test(segment);

    // Invoke-WebRequest / iwr / wget in Windows PowerShell 5.1 hangs without -UseBasicParsing
    const callsWebRequest = isPowerShellWrapper
      ? /(?:^|[\s"'({=])(?:Invoke-WebRequest|iwr|wget)\b/i.test(segment)
      : /(?:^|[({=]\s*|&\s*|\breturn\s+)(?:Invoke-WebRequest|iwr|wget)\b/i.test(segment);
    if (callsWebRequest && !/\s-UseBasicParsing\b/i.test(segment)) {
      return 'Blocked by TagsFlow harness guardrail (LRN-ORC-003): Invoke-WebRequest/iwr/wget without -UseBasicParsing hangs in Windows PowerShell 5.1. Use `curl.exe -fsS --max-time 15 ...` or add `-UseBasicParsing -TimeoutSec 15`.';
    }

    // Interactive prompts / GUI cmdlets that hang headless agent shells indefinitely
    const callsInteractiveCmdlet = isPowerShellWrapper
      ? /(?:^|[\s"'({=])(?:Read-Host|Get-Credential|Out-GridView)\b/i.test(segment)
      : /(?:^|[({=]\s*|&\s*|\breturn\s+)(?:Read-Host|Get-Credential|Out-GridView)\b/i.test(segment);
    if (callsInteractiveCmdlet || /^(?:[({]\s*)?pause(?:\s|$)/i.test(segment)) {
      return 'Blocked by TagsFlow harness guardrail (LRN-ORC-003): interactive/GUI shell commands (Read-Host, Get-Credential, Out-GridView, pause) hang headless agent sessions.';
    }
  }
  return null;
};

const checkCommand = (cmd, baseCwd) => {
  if (typeof cmd !== 'string' || !cmd.trim()) return null;

  // 1. Protect secret .env files in shell commands (handles <, >, (), $(), ``, globs; allows .env.example)
  const envTokenMatches = cmd.match(/(?:^|[\s"'=\\/<>(\[`{:,])\.env(?:[A-Za-z0-9_.*?-]*)?(?=$|[\s"'`;|&<>)\]}:,])/gi) || [];
  for (const rawToken of envTokenMatches) {
    const cleaned = rawToken.replace(/^[\s"'=\\/<>(\[`{:,]+/, '');
    if (isSecretEnvPath(cleaned)) {
      return `Blocked by TagsFlow harness guardrail: direct shell access to secret file '${cleaned}' is forbidden (use .env.example).`;
    }
  }

  // 2. Protect main & standalone from direct commits, chained checkout/switch+commit/push, and force-pushes
  const hasGitCommit = /\bgit(?:\.exe)?\b[^\n;&|]*\bcommit\b/i.test(cmd);
  const hasGitPush = /\bgit(?:\.exe)?\b[^\n;&|]*\bpush\b/i.test(cmd);
  const switchesToProtected = /\bgit(?:\.exe)?\b[^\n;&|]*\b(?:checkout|switch)\b[^\n;&|]*\b(?:main|standalone)\b/i.test(cmd);

  if (hasGitPush) {
    const hasForceFlag = /\s(?:--force|--force-with-lease|--force-if-includes|-[A-Za-z]*f[A-Za-z]*)\b/i.test(cmd);
    const hasForceRefspec = /\bpush\b[^\n;&|]*\s\+\S+/i.test(cmd);
    if (hasForceFlag || hasForceRefspec) {
      return 'Blocked by TagsFlow harness guardrail: force-pushing requires explicit manual execution by the human owner.';
    }
    if (/\bpush\b[^\n;&|]*\b(?:main|standalone)\b/i.test(cmd)) {
      return 'Blocked by TagsFlow harness guardrail: pushing to protected branch (main/standalone) requires human approval and merge.';
    }
  }

  if ((hasGitCommit || hasGitPush) && switchesToProtected) {
    return 'Blocked by TagsFlow harness guardrail: switching to and committing/pushing on protected branch (main/standalone) is forbidden.';
  }

  if (hasGitCommit || hasGitPush) {
    const effectiveCwd = extractGitCDir(cmd, baseCwd);
    const currentBranch = getCurrentBranch(effectiveCwd);
    if (PROTECTED_BRANCHES.has(currentBranch)) {
      return `Blocked by TagsFlow harness guardrail: direct git commit/push on protected branch '${currentBranch}' is forbidden. Create a focused branch first.`;
    }
  }

  // 3. Block catastrophic repo/filesystem wipes
  if (hasDestructiveCommand(cmd)) {
    return 'Blocked by TagsFlow harness guardrail: destructive removal of .git or root directories is forbidden.';
  }

  // 4. Block known hanging / interactive Windows PowerShell 5.1 commands (LRN-ORC-003)
  const psHangReason = checkHangingPowerShellCommand(cmd);
  if (psHangReason) {
    return psHangReason;
  }

  return null;
};

const main = () => {
  let raw = '';
  try {
    raw = fs.readFileSync(0, 'utf8');
  } catch {
    emit('deny', 'Blocked by TagsFlow harness guardrail: failed to read PreToolUse hook payload.');
  }

  if (!raw.trim()) emit('allow');

  let input;
  try {
    input = JSON.parse(raw);
  } catch {
    emit('deny', 'Blocked by TagsFlow harness guardrail: malformed JSON payload received by PreToolUse hook.');
  }

  const toolName = input?.toolCall?.name || '';
  const args = input?.toolCall?.args || {};
  const cwd = args.Cwd || args.cwd || input?.cwd || process.cwd();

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
