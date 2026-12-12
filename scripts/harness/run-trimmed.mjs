#!/usr/bin/env node
/**
 * Token-efficient command runner for TagsFlow AI Agentic Harness.
 *
 * Runs any command, writes the full combined stdout/stderr log to
 * `.harness/runs/<runId>/logs/<label>.log`, and prints only a concise summary
 * or ~20-30 lines around detected errors so agents do not burn context on
 * 2,000-line test/build outputs.
 *
 * Usage:
 *   node scripts/harness/run-trimmed.mjs [--cwd <dir>] [--run-id <id>] [--name <label>] [--max-lines <n>] -- <cmd> [args...]
 */

import { spawnSync } from 'node:child_process';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { redactSecrets } from './check-secrets.mjs';

const SCRIPT_DIR = path.dirname(fileURLToPath(import.meta.url));
const REPO_ROOT = path.resolve(SCRIPT_DIR, '..', '..');

const ERROR_PATTERNS = [
  /\bFAIL\b/,
  /\bFAILED\b/,
  /\bERROR\b/i,
  /AssertionError/,
  /TypeError:/,
  /ReferenceError:/,
  /SyntaxError:/,
  /TS\d{4,5}:/,
  /✖|×/,
  /Exception:/,
  /\[ERROR\]/,
  /Tests run:.*Failures: [1-9]/,
  /Tests run:.*Errors: [1-9]/,
];

const parseArgs = (argv) => {
  const separatorIdx = argv.indexOf('--');
  if (separatorIdx === -1 || separatorIdx === argv.length - 1) {
    console.error('Usage: node scripts/harness/run-trimmed.mjs [--cwd <dir>] [--run-id <id>] [--name <label>] [--max-lines <n>] -- <command> [args...]');
    process.exit(2);
  }

  const flagArgs = argv.slice(0, separatorIdx);
  const cmdArgs = argv.slice(separatorIdx + 1);

  const opts = {
    cwd: REPO_ROOT,
    runId: process.env.HARNESS_RUN_ID || 'adhoc',
    name: null,
    maxLines: 30,
  };

  for (let i = 0; i < flagArgs.length; i += 1) {
    const flag = flagArgs[i];
    const next = flagArgs[i + 1];
    if (flag === '--cwd' && next) {
      opts.cwd = path.resolve(REPO_ROOT, next);
      i += 1;
    } else if (flag === '--run-id' && next) {
      opts.runId = next;
      i += 1;
    } else if (flag === '--name' && next) {
      opts.name = next;
      i += 1;
    } else if (flag === '--max-lines' && next) {
      const parsed = Number.parseInt(next, 10);
      if (Number.isFinite(parsed) && parsed > 0) {
        opts.maxLines = parsed;
      }
      i += 1;
    }
  }

  const safeRunId = opts.runId
    .replace(/[^a-zA-Z0-9_-]+/g, '-')
    .replace(/^-+|-+$/g, '')
    .slice(0, 60) || 'adhoc';

  const label = (opts.name || cmdArgs.join('-'))
    .toLowerCase()
    .replace(/[^a-z0-9_-]+/g, '-')
    .replace(/^-+|-+$/g, '')
    .slice(0, 60) || 'command';

  return { ...opts, runId: safeRunId, label, command: cmdArgs[0], args: cmdArgs.slice(1) };
};

const stripAnsi = (text) => text.replace(/\x1B\[[0-9;]*[A-Za-z]/g, '');

const extractErrorWindow = (lines, maxLines) => {
  const hitIndices = [];
  for (let i = 0; i < lines.length; i += 1) {
    if (ERROR_PATTERNS.some((pattern) => pattern.test(lines[i]))) {
      hitIndices.push(i);
    }
  }

  if (hitIndices.length === 0) {
    return lines.slice(-maxLines);
  }

  const selected = new Set();
  const before = 2;
  const after = 4;

  for (const idx of hitIndices) {
    const start = Math.max(0, idx - before);
    const end = Math.min(lines.length - 1, idx + after);
    for (let j = start; j <= end; j += 1) {
      selected.add(j);
      if (selected.size >= maxLines) break;
    }
    if (selected.size >= maxLines) break;
  }

  const sorted = [...selected].sort((a, b) => a - b);
  const excerpt = [];
  let prev = -2;
  for (const idx of sorted) {
    if (prev !== -2 && idx > prev + 1) {
      excerpt.push('... [lines omitted] ...');
    }
    excerpt.push(`${idx + 1}: ${lines[idx]}`);
    prev = idx;
  }
  return excerpt;
};

const UNSAFE_WIN_CMD_CHARS = /[&|<>^%!\r\n]/;

const quoteWinCmdArg = (arg) => {
  if (/^[a-zA-Z0-9_./:@\\=-]+$/.test(arg)) return arg;
  return `"${arg.replace(/"/g, '""')}"`;
};

const runCommand = (command, args, cwd) => {
  const baseOptions = {
    cwd,
    encoding: 'utf8',
    maxBuffer: 20 * 1024 * 1024,
  };

  const direct = spawnSync(command, args, { ...baseOptions, shell: false });
  if (process.platform === 'win32' && direct.error && direct.error.code === 'ENOENT') {
    const tokens = [command, ...args];
    const unsafe = tokens.find((t) => UNSAFE_WIN_CMD_CHARS.test(t));
    if (unsafe) {
      return {
        status: 1,
        stdout: '',
        stderr: '',
        error: new Error(`Refused Windows cmd.exe shim fallback due to unsafe shell metacharacter in argument.`),
      };
    }
    const cmdLine = tokens.map(quoteWinCmdArg).join(' ');
    return spawnSync(cmdLine, { ...baseOptions, shell: true });
  }
  return direct;
};

const main = () => {
  const config = parseArgs(process.argv.slice(2));
  const startedAt = Date.now();

  const runsRoot = path.resolve(REPO_ROOT, '.harness', 'runs');
  const logDir = path.resolve(runsRoot, config.runId, 'logs');
  const logFile = path.resolve(logDir, `${config.label}.log`);
  if (!logFile.startsWith(`${runsRoot}${path.sep}`)) {
    console.error('[run-trimmed] Refused log path outside .harness/runs/');
    process.exit(2);
  }
  fs.mkdirSync(logDir, { recursive: true });

  const result = runCommand(config.command, config.args, config.cwd);

  const durationMs = Date.now() - startedAt;
  const errorLine = result.error ? `\n[spawn-error] ${result.error.message}` : '';
  const rawOutput = `${result.stdout || ''}${result.stderr ? `\n${result.stderr}` : ''}${errorLine}`;
  const cleanOutput = redactSecrets(stripAnsi(rawOutput).replace(/\r\n/g, '\n'));
  fs.writeFileSync(logFile, cleanOutput, 'utf8');

  const lines = cleanOutput.split('\n').filter((line, idx, arr) => !(idx === arr.length - 1 && line === ''));
  const exitCode = typeof result.status === 'number' ? result.status : 1;
  const relLogPath = path.relative(REPO_ROOT, logFile).replace(/\\/g, '/');

  console.log(`[run-trimmed] label=${config.label} exit=${exitCode} durationMs=${durationMs} totalLines=${lines.length} fullLog=${relLogPath}`);

  if (exitCode === 0) {
    const tail = lines.slice(-Math.min(8, config.maxLines));
    if (tail.length > 0) {
      console.log('--- summary (tail) ---');
      console.log(tail.join('\n'));
    }
  } else {
    const excerpt = extractErrorWindow(lines, config.maxLines);
    console.log(`--- error excerpt (max ${config.maxLines} lines; full log at ${relLogPath}) ---`);
    console.log(excerpt.join('\n'));
  }

  process.exit(exitCode);
};

main();
