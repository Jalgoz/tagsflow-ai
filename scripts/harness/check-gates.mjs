#!/usr/bin/env node
/**
 * Path-aware deterministic quality gate runner for TagsFlow AI.
 *
 * Detects changed paths (compared to `main` plus working tree) or runs all
 * gates with `--all`, executing verbose checks through `run-trimmed.mjs`.
 *
 * Usage:
 *   node scripts/harness/check-gates.mjs [--all] [--run-id <id>]
 */

import { execFileSync, spawnSync } from 'node:child_process';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const SCRIPT_DIR = path.dirname(fileURLToPath(import.meta.url));
const REPO_ROOT = path.resolve(SCRIPT_DIR, '..', '..');
const MAVEN_VERIFY_ARGS = ['--batch-mode', 'verify'];
const BACKEND_VERIFY_COMMAND = process.platform === 'win32'
  ? ['cmd.exe', '/d', '/s', '/c', '.\\mvnw.cmd', ...MAVEN_VERIFY_ARGS]
  : ['bash', './mvnw', ...MAVEN_VERIFY_ARGS];

const parseArgs = (argv) => {
  let runAll = false;
  let runId = process.env.HARNESS_RUN_ID || 'gates';
  for (let i = 0; i < argv.length; i += 1) {
    if (argv[i] === '--all') runAll = true;
    if (argv[i] === '--run-id' && argv[i + 1]) {
      runId = argv[i + 1];
      i += 1;
    }
  }
  return { runAll, runId };
};

const resolveBaseRef = () => {
  for (const ref of ['main', 'origin/main']) {
    try {
      execFileSync('git', ['rev-parse', '--verify', ref], { cwd: REPO_ROOT, stdio: 'ignore' });
      return ref;
    } catch {
      // Try next base ref
    }
  }
  return null;
};

const getChangedFiles = () => {
  const baseRef = resolveBaseRef();
  if (!baseRef) return null;

  const files = new Set();
  const commands = [
    ['diff', '--name-only', '-z', `${baseRef}...HEAD`],
    ['diff', '--name-only', '-z'],
    ['diff', '--name-only', '-z', '--cached'],
    ['ls-files', '-z', '--others', '--exclude-standard'],
  ];

  for (const args of commands) {
    try {
      const out = execFileSync('git', args, { cwd: REPO_ROOT, encoding: 'utf8', stdio: ['ignore', 'pipe', 'ignore'] });
      for (const file of out.split('\0')) {
        if (file) files.add(file);
      }
    } catch {
      // A partial path list cannot safely determine which gates to skip.
      return null;
    }
  }
  return [...files];
};

const runStep = (name, args, { cwd = REPO_ROOT, trimmed = false, runId = 'gates' } = {}) => {
  const startedAt = Date.now();
  let res;
  if (trimmed) {
    res = spawnSync(
      process.execPath,
      [
        path.join(SCRIPT_DIR, 'run-trimmed.mjs'),
        '--cwd',
        cwd,
        '--run-id',
        runId,
        '--name',
        name,
        '--',
        ...args,
      ],
      { cwd: REPO_ROOT, stdio: 'inherit' }
    );
  } else {
    res = spawnSync(args[0], args.slice(1), {
      cwd,
      stdio: 'inherit',
      shell: false,
    });
  }

  const passed = res.status === 0;
  return {
    gate: name,
    command: args.join(' '),
    passed,
    durationMs: Date.now() - startedAt,
  };
};

const main = () => {
  const { runAll: requestedAll, runId } = parseArgs(process.argv.slice(2));
  const discoveredFiles = requestedAll ? [] : getChangedFiles();
  const runAll = requestedAll || discoveredFiles === null;
  const changed = discoveredFiles ?? [];
  if (discoveredFiles === null) {
    console.warn('[check-gates] WARN: could not determine changed files from Git; running all gates.');
  }

  const touchedFrontend = runAll || changed.some((f) => f.startsWith('frontend/') && f !== 'frontend/AGENTS.md');
  const touchedBackend = runAll || changed.some((f) => f.startsWith('backend/') && f !== 'backend/AGENTS.md');
  const touchedHarness =
    runAll ||
    changed.some(
      (f) =>
        f.startsWith('.harness/') ||
        f.startsWith('.agents/') ||
        f.startsWith('.codex/') ||
        f.startsWith('scripts/harness/') ||
        f === 'docs/ai-workflow.md' ||
        f.endsWith('AGENTS.md')
    );

  const results = [];

  // Always-on gates
  results.push(runStep('secrets-scan', [process.execPath, 'scripts/harness/check-secrets.mjs']));
  results.push(runStep('openspec-validate', ['openspec', 'validate', '--all', '--strict'], { trimmed: true, runId }));

  if (touchedHarness) {
    results.push(runStep('validate-harness', [process.execPath, 'scripts/harness/validate-harness.mjs']));
  }

  if (touchedFrontend) {
    const feDir = path.join(REPO_ROOT, 'frontend');
    if (!fs.existsSync(path.join(feDir, 'node_modules'))) {
      results.push({
        gate: 'frontend-deps',
        command: 'check frontend/node_modules',
        passed: false,
        durationMs: 0,
      });
      console.error('[check-gates] FAIL: frontend/node_modules is missing. Run "npm ci" inside frontend/ first.');
    } else {
      results.push(runStep('frontend-lint', ['npm', 'run', 'lint'], { cwd: feDir, trimmed: true, runId }));
      results.push(runStep('frontend-test', ['npm', 'run', 'test'], { cwd: feDir, trimmed: true, runId }));
      results.push(runStep('frontend-build', ['npm', 'run', 'build'], { cwd: feDir, trimmed: true, runId }));
    }
  }

  const backendPomExists = fs.existsSync(path.join(REPO_ROOT, 'backend', 'pom.xml'));
  if (touchedBackend && backendPomExists) {
    const beDir = path.join(REPO_ROOT, 'backend');
    results.push(runStep('backend-verify', BACKEND_VERIFY_COMMAND, { cwd: beDir, trimmed: true, runId }));
  } else if (touchedBackend && !backendPomExists) {
    console.log('[check-gates] INFO: backend/ touched, but backend/pom.xml does not exist yet — Maven verify skipped.');
  }

  console.log('\n=== TagsFlow AI Gate Summary ===');
  for (const r of results) {
    console.log(`  ${r.passed ? 'PASS' : 'FAIL'}  ${r.gate} (${r.durationMs}ms)`);
  }

  const failed = results.filter((r) => !r.passed);
  if (failed.length > 0) {
    console.error(`\n[check-gates] FAILED (${failed.length}/${results.length} gates failed).`);
    process.exit(1);
  }
  console.log(`\n[check-gates] PASS (${results.length}/${results.length} gates passed).`);
};

main();
